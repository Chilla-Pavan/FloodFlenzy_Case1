import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.Queue;

public class FloodFrenzy extends JFrame {
    final int n = 13;
    final int numColors = 5;
    final int MAX_LEVELS = 3;

    // Base points awarded for winning a level
    final int BASE_WIN_SCORE = 100;

    // Player details
    String playerName = "Player";

    // Turn State
    boolean isPlayerTurn = true;
    boolean gameEnded = false;

    // NEW: who starts this match

    boolean playerStartsThisGame = true;

    // Win Tracking - playerLevelWins/botLevelWins track levels completed
    int currentLevel = 1;
    int playerLevelWins = 0;
    int botLevelWins = 0;

    // Player state
    int[][] grid = new int[n][n];
    boolean[][] flooded = new boolean[n][n];
    boolean[][] obstacle = new boolean[n][n];
    int[][] cellSizes = new int[n][n];
    Point thief;
    int movesTaken = 0;

    // Scoring logic
    int playerStartGreedy = 0;
    int greedyMinToThief = 0;
    int allowedMoves = 0;
    int score = 0;

    // CPU state
    int[][] gridCpu = new int[n][n];
    boolean[][] floodedCpu = new boolean[n][n];
    boolean[][] obstacleCpu = new boolean[n][n];
    int[][] cellSizesCpu = new int[n][n];
    Point thiefCpu;
    int movesTakenCpu = 0;

    int cpuStartGreedy = 0;
    int greedyMinToThiefCpu = 0;
    int allowedMovesCpu = 0;
    int scoreCpu = 0;

    Random rand = new Random();

    // UI Components
    JPanel playerBoardPanel, cpuBoardPanel, controlPanel;
    JLabel scoreLabel, movesLabel, minMovesLabel, allowedLabel, winsLabel;
    JLabel cpuScoreLabel, cpuMovesLabel, cpuMinMovesLabel, cpuAllowedLabel, cpuWinsLabel;
    JLabel statusLabel, levelDisplayLabel;
    JLabel timerLabel;
    JLabel playerProbLabel, cpuProbLabel;
    JLabel undoLeftLabel, shuffleLeftLabel, hintsLeftLabel;

    // Score flash helpers
    Color scoreLabelOriginalForeground;
    Border scoreLabelOriginalBorder;
    javax.swing.Timer scoreFlashTimer; 


    JButton[] colorButtons;
    JButton questionBtn, skipRoundBtn, undoBtn, redoBtn, hintBtn, cbToggle, replayBtn;

    // Global settings
    boolean colorblindMode = false;

    // Difficulty-based palettes
 // Difficulty-based palettes
    final Color[][] difficultyPalettes = {
            // EASY – bright, high contrast
            {
                    new Color(255, 80, 80),   // strong red
                    new Color(80, 220, 80),   // strong green
                    new Color(80, 80, 255),   // strong blue
                    new Color(255, 220, 80),  // strong yellow
                    new Color(220, 80, 220)   // strong magenta
            },
            // MEDIUM – slightly toned but still vivid
            {
                    new Color(255, 120, 120),
                    new Color(120, 255, 120),
                    new Color(120, 120, 255),
                    new Color(255, 255, 120),
                    new Color(255, 120, 255)
            },
            // HARD – darker, still very distinct
            {
                    new Color(200, 40, 40),   // dark red
                    new Color(40, 160, 40),   // dark green
                    new Color(40, 40, 180),   // dark blue
                    new Color(200, 200, 40),  // dark yellow
                    new Color(140, 40, 140)   // dark magenta
            }
    };


    final Color[] paletteColorblind = {
            new Color(230, 159, 0),
            new Color(86, 180, 233),
            new Color(0, 158, 115),
            new Color(240, 228, 66),
            new Color(204, 121, 167)
    };

    // CPU difficulty
    enum Difficulty {EASY, MEDIUM, HARD}

    Difficulty cpuDifficulty = Difficulty.MEDIUM;

    // Active palette chosen at start of game to keep colors consistent across levels
    Color[] activePalette = difficultyPalettes[1];

    // Undo / Redo stacks
    Deque<GameSnapshot> undoStack = new ArrayDeque<>();
    Deque<GameSnapshot> redoStack = new ArrayDeque<>();
    final int UNDO_LIMIT = 50;

    // Per-round limits (undo/shuffle)
    int undoLeft = 3;
    int shuffleLeft = 1;
    int hintsLeft = 3;

    // Challenge timer
    javax.swing.Timer challengeTimer;
    int challengeTimeSeconds = 60;
    int challengeRemainingSeconds = 0;
    boolean inChallengeMode = false;

    // High scores
    final Path highScoreFile = Paths.get(System.getProperty("user.home"), ".flood_highscores_vs_cpu");
    List<Integer> topScores = new ArrayList<>();

    // Question Bank
    List<Question> questionBank = Arrays.asList(
            new Question("What is 3 + 4?", "7"),
            new Question("What is 15 - 6?", "9"),
            new Question("What is 6 * 7?", "42"),
            new Question("What is 81 / 9?", "9"),
            new Question("What is 12 * 12?", "144"),
            new Question("What is 2 ^ 3?", "8"),
            new Question("Square root of 64?", "8"),
            new Question("100 / 4?", "25"),
            new Question("50 - 25?", "25"),
            new Question("3 * 3 * 3?", "27"),
            new Question("Is 5 a prime number? (yes/no)", "yes"),
            new Question("First letter of 'Java'?", "j"),
            new Question("Days in a week?", "7"),
            new Question("10 + 20 - 5?", "25"),
            new Question("Zero times ten?", "0")
    );

    // Replay history
    List<FullSnapshot> replayHistory = new ArrayList<>();

    // Turn timer
    javax.swing.Timer countdownTimer;
    int turnTimeSeconds = 20; // default, can vary by difficulty
    int remainingSeconds = 0;

    public FloodFrenzy() {
        super("Flood Catch Thief - Best of 3");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        askPlayerName();

        try {
            loadHighScores();

            // Choose difficulty first
            askCpuDifficulty();

            // Randomize starter
            playerStartsThisGame = true;
            isPlayerTurn = true;

            // Init Logic
            initRoundState(true);
            initRoundState(false);

            // Init UI
            initBoards();
            initControls();
            initMenuBar();

            // Initial Calculations
            recomputeGreedyToThief();
            playerStartGreedy = greedyMinToThief;
            // Make min moves same for both player and CPU (use player's greedy estimate)
            cpuStartGreedy = playerStartGreedy;
            greedyMinToThiefCpu = greedyMinToThief;
            cpuMinMovesLabel.setText("Min Moves: " + formatGreedyMin(greedyMinToThiefCpu));

            computeAllowedMoves();
            computeAllowedMovesCpu();

            updateLabels();

            // Split pane
            JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, playerBoardPanel, cpuBoardPanel);
            split.setResizeWeight(0.5);
            split.setDividerLocation(0.5);
            add(split, BorderLayout.CENTER);

            setExtendedState(JFrame.MAXIMIZED_BOTH);
            setVisible(true);

            addComponentListener(new java.awt.event.ComponentAdapter() {
                public void componentResized(java.awt.event.ComponentEvent evt) {
                    playerBoardPanel.repaint();
                    cpuBoardPanel.repaint();
                    split.setDividerLocation(0.5);
                }
            });

            // Start timer for whoever is first
            if (playerStartsThisGame) {
                passTurnToPlayer();
            } else {
                passTurnToCpu();
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    void askPlayerName() {
        String name = JOptionPane.showInputDialog(null, "Enter your name:", "Player Name", JOptionPane.QUESTION_MESSAGE);
        if (name != null && !name.trim().isEmpty()) {
            playerName = name.trim();
            if (playerName.length() > 10) playerName = playerName.substring(0, 10);
        } else {
            playerName = "Player";
        }
    }

    void askCpuDifficulty() {
        String[] opts = {"Easy", "Medium", "Hard"};
        int choice = JOptionPane.showOptionDialog(null, "Choose CPU difficulty:", "Difficulty",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[1]);
        if (choice == 0) cpuDifficulty = Difficulty.EASY;
        else if (choice == 2) cpuDifficulty = Difficulty.HARD;
        else cpuDifficulty = Difficulty.MEDIUM;

        // Choose a fixed palette for the entire game so levels don't change visual theme
        switch (cpuDifficulty) {
            case EASY: activePalette = difficultyPalettes[0]; break;
            case HARD: activePalette = difficultyPalettes[2]; break;
            case MEDIUM:
            default:
                activePalette = difficultyPalettes[1]; break;
        }

        setPerRoundLimitsForDifficulty();
    }

    void setPerRoundLimitsForDifficulty() {
        int baseTime;

        switch (cpuDifficulty) {
            case EASY:
                baseTime = 30;
                undoLeft = 5;
                shuffleLeft = 3;
                break;

            case MEDIUM:
                baseTime = 20;
                undoLeft = 3;
                shuffleLeft = 1;
                break;

            case HARD:
                baseTime = 15;
                undoLeft = 1;
                shuffleLeft = 0;
                break;

            default:
                baseTime = 30;
        }

        // Set fixed per-difficulty time (no per-level decrease)
        turnTimeSeconds = baseTime;

        hintsLeft = 3;

        updateUndoLabel();
        updateShuffleLabel();
        updateHintsLabel();
    }


    void initRoundState(boolean isPlayer) {
        boolean validMap = false;

        while (!validMap) {
            if (isPlayer) {
                initGrid(grid, obstacle);
                initCellSizes(cellSizes);

                // shared thief for the round
                if (thief == null) {
                    thief = initThief(null, obstacle);
                }

                resetFlooded(flooded);
                placeObstaclesForRound(obstacle, currentLevel, thief);
                if (isPathPossible(grid, obstacle, thief)) validMap = true;
            } else {
                initGrid(gridCpu, obstacleCpu);
                initCellSizes(cellSizesCpu);

                if (thief != null) {
                    thiefCpu = new Point(thief.x, thief.y);
                } else {
                    thiefCpu = initThief(null, obstacleCpu);
                }

                resetFlooded(floodedCpu);
                placeObstaclesForRound(obstacleCpu, currentLevel, thiefCpu);
                if (isPathPossible(gridCpu, obstacleCpu, thiefCpu)) validMap = true;
            }
        }
    }

    boolean isPathPossible(int[][] g, boolean[][] obs, Point target) {
        if (obs[0][0] || (target != null && obs[target.x][target.y])) return false;

        boolean[][] visited = new boolean[n][n];
        Queue<Point> q = new LinkedList<>();
        q.add(new Point(0, 0));
        visited[0][0] = true;

        while (!q.isEmpty()) {
            Point p = q.poll();
            if (target != null && p.x == target.x && p.y == target.y) return true;

            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = p.x + d[0];
                int ny = p.y + d[1];
                if (nx >= 0 && nx < n && ny >= 0 && ny < n && !visited[nx][ny] && !obs[nx][ny]) {
                    visited[nx][ny] = true;
                    q.add(new Point(nx, ny));
                }
            }
        }
        return target == null;
    }

    void initGrid(int[][] g, boolean[][] obs) {
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                g[i][j] = rand.nextInt(numColors);
                obs[i][j] = false;
            }
    }

    void initCellSizes(int[][] s) {
        for (int i = 0; i < n; i++) Arrays.fill(s[i], 50);
    }

    Point initThief(Point currentThief, boolean[][] obs) {
        Point newThief = null;
        for (int attempts = 0; attempts < 1000; attempts++) {
            int x = rand.nextInt(n);
            int y = rand.nextInt(n);
            if ((x + y > n - 1) && !obs[x][y]) {
                newThief = new Point(x, y);
                break;
            }
        }
        if (newThief == null) newThief = new Point(n - 1, n - 1);
        return newThief;
    }

    void placeObstaclesForRound(boolean[][] obs, int level, Point t) {

        for (int i = 0; i < n; i++) Arrays.fill(obs[i], false);

        int obstacleCount = 0;

        if (cpuDifficulty == Difficulty.EASY) {
            return; // ⛔ NO obstacles initially
        }

        if (cpuDifficulty == Difficulty.MEDIUM) {
            obstacleCount = 2 * level;
        }

        if (cpuDifficulty == Difficulty.HARD) {
            obstacleCount = 4 * level;
        }

        int placed = 0;
        int attempts = 0;

        while (placed < obstacleCount && attempts++ < 3000) {
            int x = rand.nextInt(n);
            int y = rand.nextInt(n);

            if ((x == 0 && y == 0) || (t != null && x == t.x && y == t.y)) continue;
            if (obs[x][y]) continue;

            // ⬇ HARD mode = place near shortest path
            if (cpuDifficulty == Difficulty.HARD && rand.nextBoolean()) {
                if (Math.abs(x - t.x) + Math.abs(y - t.y) < n / 2) {
                    obs[x][y] = true;
                    placed++;
                }
            } else {
                obs[x][y] = true;
                placed++;
            }
        }
    }


    void resetFlooded(boolean[][] f) {
        for (int i = 0; i < n; i++) Arrays.fill(f[i], false);
        f[0][0] = true;
    }

    // Boards
    void initBoards() {
        playerBoardPanel = createBoardPanel(true);
        cpuBoardPanel = createBoardPanel(false);
    }

    void drawBackgroundEffect(Graphics g, int w, int h, int offsetX, int offsetY, int boardSize, boolean isPlayerSide) {
        Color waterDeep = isPlayerSide ? new Color(0, 100, 150, 100) : new Color(150, 50, 0, 100);
        Color waterShallow = new Color(100, 200, 255, 100);

        Graphics2D g2d = (Graphics2D) g;
        GradientPaint gp = new GradientPaint(
                offsetX, offsetY + boardSize, waterDeep,
                offsetX, offsetY, waterShallow);

        g2d.setPaint(gp);
        g2d.fillRect(offsetX, offsetY, boardSize, boardSize);

        g2d.setColor(new Color(0, 0, 0, 30));
        int cellSize = boardSize / n;
        for (int i = 0; i <= n; i++) {
            g2d.drawLine(offsetX, offsetY + i * cellSize, offsetX + boardSize, offsetY + i * cellSize);
            g2d.drawLine(offsetX + i * cellSize, offsetY, offsetX + i * cellSize, offsetY + boardSize);
        }
    }

    JPanel createBoardPanel(boolean playerSide) {
        return new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Color[] pal = getPalette();
                if (pal == null) return;

                int w = getWidth();
                int h = getHeight();
                int padding = 20;
                int boardPixelSize = Math.min(w, h) - padding;
                int cellSize = boardPixelSize / n;
                boardPixelSize = cellSize * n;

                int offsetX = (w - boardPixelSize) / 2;
                int offsetY = (h - boardPixelSize) / 2;

                int[][] useGrid = playerSide ? grid : gridCpu;
                boolean[][] useFlooded = playerSide ? flooded : floodedCpu;
                boolean[][] useObstacle = playerSide ? obstacle : obstacleCpu;
                Point useThief = playerSide ? thief : thiefCpu;

                drawBackgroundEffect(g, w, h, offsetX, offsetY, boardPixelSize, playerSide);

                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {
                        int colorIndex = useGrid[i][j];
                        if (colorIndex < 0 || colorIndex >= pal.length) colorIndex = 0;
                        Color c = pal[colorIndex];
                        int slotX = offsetX + (j * cellSize);
                        int slotY = offsetY + (i * cellSize);

                        Color base = useFlooded[i][j] ? c.darker() : c;

                        g.setColor(base);
                        g.fillRect(slotX, slotY, cellSize, cellSize);

                        if (useObstacle[i][j]) {
                            g.setColor(Color.DARK_GRAY);
                            g.fillRect(slotX, slotY, cellSize, cellSize);
                            g.setColor(Color.BLACK);
                            Graphics2D g2 = (Graphics2D) g;
                            g2.setStroke(new BasicStroke(2));
                            g2.drawLine(slotX + 5, slotY + 5, slotX + cellSize - 5, slotY + cellSize - 5);
                            g2.drawLine(slotX + cellSize - 5, slotY + 5, slotX + 5, slotY + cellSize - 5);
                            g2.setStroke(new BasicStroke(1));
                        }

                        g.setColor(Color.BLACK);
                        g.drawRect(slotX, slotY, cellSize, cellSize);
                    }
                }

                if (useThief != null && !useObstacle[useThief.x][useThief.y]) {
                    int slotX = offsetX + (useThief.y * cellSize);
                    int slotY = offsetY + (useThief.x * cellSize);
                    int ovalSize = cellSize / 2;
                    int off = (cellSize - ovalSize) / 2;
                    g.setColor(Color.RED);
                    g.fillOval(slotX + off, slotY + off, ovalSize, ovalSize);
                    g.setColor(Color.WHITE);
                    g.drawOval(slotX + off, slotY + off, ovalSize, ovalSize);
                }

                g.setColor(Color.BLACK);
                g.setFont(new Font("Arial", Font.BOLD, 14));
                String title = playerSide ? playerName.toUpperCase() : "BOT";
                g.drawString(title, offsetX, offsetY - 5);

                if (playerSide && !isPlayerTurn && !gameEnded) {
                    g.setColor(new Color(255, 255, 255, 100));
                    g.fillRect(offsetX, offsetY, boardPixelSize, boardPixelSize);
                }
            }
        };
    }

    // Controls
    void initControls() {
        controlPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5));
        controlPanel.setPreferredSize(new Dimension(0, 160));
        add(controlPanel, BorderLayout.SOUTH);

        JPanel pScore = new JPanel(new GridLayout(6, 1));
        scoreLabel = new JLabel(playerName + " Score: 0");
        // store visuals so we can flash when penalties occur
        scoreLabelOriginalForeground = scoreLabel.getForeground();
        scoreLabelOriginalBorder = scoreLabel.getBorder();
        movesLabel = new JLabel("Moves: 0");
        minMovesLabel = new JLabel("Min Moves: 0");
        allowedLabel = new JLabel("Allowed: --");
        winsLabel = new JLabel("LEVEL WINS: 0");
        winsLabel.setForeground(new Color(0, 100, 0));
        winsLabel.setFont(new Font("Arial", Font.BOLD, 12));
        playerProbLabel = new JLabel("Win%: 50%");
        pScore.add(scoreLabel);
        pScore.add(movesLabel);
        pScore.add(minMovesLabel);
        pScore.add(allowedLabel);
        pScore.add(winsLabel);
        pScore.add(playerProbLabel);
        controlPanel.add(pScore);

        JPanel pBtn = new JPanel(new GridLayout(2, 3, 5, 5));
        colorButtons = new JButton[numColors];
        for (int c = 0; c < numColors; c++) {
            JButton btn = new JButton();
            btn.setPreferredSize(new Dimension(50, 40));
            btn.setBackground(getPalette()[c]);
            btn.setOpaque(true);
            btn.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
            final int colorIndex = c;
            btn.addActionListener(e -> playerMove(colorIndex));
            colorButtons[c] = btn;
            pBtn.add(btn);
        }
        controlPanel.add(pBtn);

        JPanel pUtils = new JPanel(new GridLayout(4, 2, 5, 5));
        questionBtn = new JButton("Challenge");
        questionBtn.addActionListener(e -> askChallengeQuestion());
        pUtils.add(questionBtn);

        skipRoundBtn = new JButton("Shuffle");
        skipRoundBtn.addActionListener(e -> doShuffle());
        pUtils.add(skipRoundBtn);

        undoBtn = new JButton("Undo");
        undoBtn.setEnabled(false);
        undoBtn.addActionListener(e -> performUndo());
        pUtils.add(undoBtn);

        redoBtn = new JButton("Redo");
        redoBtn.setEnabled(false);
        redoBtn.addActionListener(e -> performRedo());
        pUtils.add(redoBtn);

        hintBtn = new JButton("Hint");
        hintBtn.addActionListener(e -> showHint());
        pUtils.add(hintBtn);

        cbToggle = new JButton("Theme");
        cbToggle.addActionListener(e -> toggleColorblind());
        pUtils.add(cbToggle);

        replayBtn = new JButton("Replay");
        replayBtn.addActionListener(e -> replayLastRound());
        pUtils.add(replayBtn);

        controlPanel.add(pUtils);

        JPanel cScore = new JPanel(new GridLayout(6, 1));
        cpuScoreLabel = new JLabel("Bot Score: 0");
        cpuMovesLabel = new JLabel("Moves: 0");
        cpuMinMovesLabel = new JLabel("Min Moves: 0");
        cpuAllowedLabel = new JLabel("Allowed: --");
        cpuWinsLabel = new JLabel("LEVEL WINS: 0");
        cpuWinsLabel.setForeground(Color.RED);
        cpuWinsLabel.setFont(new Font("Arial", Font.BOLD, 12));
        cpuProbLabel = new JLabel("Win%: 50%");
        cScore.add(cpuScoreLabel);
        cScore.add(cpuMovesLabel);
        cScore.add(cpuMinMovesLabel);
        cScore.add(cpuAllowedLabel);
        cScore.add(cpuWinsLabel);
        cScore.add(cpuProbLabel);
        controlPanel.add(cScore);

        JPanel topPanel = new JPanel(new BorderLayout());
        statusLabel = new JLabel("Your Turn!", SwingConstants.CENTER);
        statusLabel.setFont(new Font("Arial", Font.BOLD, 16));
        levelDisplayLabel = new JLabel("LEVEL: 1 / 3 ", SwingConstants.RIGHT);
        levelDisplayLabel.setFont(new Font("Arial", Font.BOLD, 14));
        levelDisplayLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));

        timerLabel = new JLabel("", SwingConstants.LEFT);
        timerLabel.setFont(new Font("Arial", Font.BOLD, 14));
        timerLabel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));

        JPanel leftTop = new JPanel(new FlowLayout(FlowLayout.LEFT));
        undoLeftLabel = new JLabel("Undo left: " + undoLeft);
        shuffleLeftLabel = new JLabel("Shuffle left: " + shuffleLeft);
        hintsLeftLabel = new JLabel("Hints left: " + hintsLeft);
        leftTop.add(undoLeftLabel);
        leftTop.add(Box.createHorizontalStrut(10));
        leftTop.add(shuffleLeftLabel);
        leftTop.add(Box.createHorizontalStrut(10));
        leftTop.add(hintsLeftLabel);

        topPanel.add(leftTop, BorderLayout.NORTH);
        topPanel.add(statusLabel, BorderLayout.CENTER);
        topPanel.add(levelDisplayLabel, BorderLayout.EAST);
        topPanel.add(timerLabel, BorderLayout.WEST);
        add(topPanel, BorderLayout.NORTH);
    }

    void toggleColorblind() {
        colorblindMode = !colorblindMode;
        for (int i = 0; i < colorButtons.length; i++)
            colorButtons[i].setBackground(getPalette()[i]);
        playerBoardPanel.repaint();
        cpuBoardPanel.repaint();
    }

    Color[] getPalette() {
        if (colorblindMode) return paletteColorblind;
        return activePalette != null ? activePalette : difficultyPalettes[1];
    }

    void playerMove(int colorIndex) {
        if (!isPlayerTurn || gameEnded) return;

        if (allowedMoves != Integer.MAX_VALUE / 4 && movesTaken >= allowedMoves) {
            checkLossCondition();
            return;
        }

        int oldColor = grid[0][0];
        if (oldColor == colorIndex) return;

        pushSnapshot();
        floodColor(colorIndex);
        movesTaken++;
        movesLabel.setText("Moves: " + movesTaken);

        recordFullSnapshot("Player");

        recomputeGreedyToThief();
        playerBoardPanel.repaint();

        boolean levelWon = checkLevelWin(true);
        checkLossCondition();

        stopTurnTimer();
        if (!levelWon && !gameEnded) {
            passTurnToCpu();
        }
    }

    void passTurnToCpu() {
        if (gameEnded) return;
        
        stopTurnTimer();
        
        isPlayerTurn = false;
        statusLabel.setText("Bot is thinking...");
        statusLabel.setForeground(Color.RED);
        setControlsEnabled(false);
        playerBoardPanel.repaint();

        int delay;
        switch (cpuDifficulty) {
            case EASY:
                delay = 1200 + rand.nextInt(1000);
                break;
            case MEDIUM:
                delay = 900 + rand.nextInt(400);
                break;
            case HARD:
                delay = 300 + rand.nextInt(300);
                break;
            default:
                delay = 800;
        }

        javax.swing.Timer t = new javax.swing.Timer(delay, e -> cpuMakeMove());
        t.setRepeats(false);
        t.start();
    }

    void passTurnToPlayer() {

        if (gameEnded) return;

        isPlayerTurn = true;
        statusLabel.setText("Your Turn!");
        statusLabel.setForeground(new Color(0, 100, 0));
        setControlsEnabled(true);
        playerBoardPanel.repaint();

        // ✅ START TIMER ONLY IF NOT RUNNING
        if (countdownTimer == null || !countdownTimer.isRunning()) {
            startTurnTimer();
        }
    }


    void setControlsEnabled(boolean enabled) {
        for (JButton b : colorButtons) b.setEnabled(enabled);
        questionBtn.setEnabled(enabled);
        skipRoundBtn.setEnabled(enabled && shuffleLeft > 0);
        undoBtn.setEnabled(enabled && !undoStack.isEmpty() && undoLeft > 0);
        hintBtn.setEnabled(enabled);
        cbToggle.setEnabled(enabled);
    }

    void doShuffle() {
        if (!isPlayerTurn) return;
        if (shuffleLeft <= 0) {
            JOptionPane.showMessageDialog(this, "No shuffles left this round.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Shuffle non-flooded cells? This uses one shuffle.", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            pushSnapshot();
            minimizedShuffleRemaining(grid, flooded, obstacle);
            resetRoundKeepScore();
            shuffleLeft--;
            updateShuffleLabel();
            playerBoardPanel.repaint();
            recordFullSnapshot("Shuffle");
            passTurnToCpu();
        }
    }

    void minimizedShuffleRemaining(int[][] g, boolean[][] f, boolean[][] obs) {
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (!f[i][j] && !obs[i][j]) {

                    if (cpuDifficulty == Difficulty.HARD) {
                        int newColor;
                        do {
                            newColor = rand.nextInt(numColors);
                        } while (newColor == g[0][0]);
                        g[i][j] = newColor;
                    } else {
                        g[i][j] = rand.nextInt(numColors);
                    }
                }
            }
        }
    }


    // Core Logic
    void floodColor(int color) {
        if (color < 0 || color >= numColors) return;
        if (grid[0][0] == color) return;
        Queue<Point> q = new LinkedList<>();
        boolean[][] visited = new boolean[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (flooded[i][j]) {
                    q.add(new Point(i, j));
                    visited[i][j] = true;
                }
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (flooded[i][j]) grid[i][j] = color;
        while (!q.isEmpty()) {
            Point p = q.poll();
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = p.x + d[0], ny = p.y + d[1];
                if (nx >= 0 && nx < n && ny >= 0 && ny < n && !visited[nx][ny]) {
                    if (obstacle[nx][ny]) continue;
                    if (grid[nx][ny] == color) {
                        flooded[nx][ny] = true;
                        visited[nx][ny] = true;
                        q.add(new Point(nx, ny));
                    }
                }
            }
        }
    }

    void floodColorCpu(int color) {
        if (color < 0 || color >= numColors) return;
        floodedCpu[0][0] = true;
        if (gridCpu[0][0] == color) return;
        Queue<Point> q = new LinkedList<>();
        boolean[][] visited = new boolean[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (floodedCpu[i][j]) {
                    q.add(new Point(i, j));
                    visited[i][j] = true;
                }

        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (floodedCpu[i][j])
                    gridCpu[i][j] = color;
        while (!q.isEmpty()) {
            Point p = q.poll();
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = p.x + d[0], ny = p.y + d[1];
                if (nx >= 0 && nx < n && ny >= 0 && ny < n && !visited[nx][ny]) {
                    if (obstacleCpu[nx][ny]) continue;
                    if (gridCpu[nx][ny] == color) {
                        floodedCpu[nx][ny] = true;
                        visited[nx][ny] = true;
                        q.add(new Point(nx, ny));
                    }
                }
            }
        }
    }

    // CPU AI
    void cpuMakeMove() {
        if (gameEnded) return;

        if (thiefCpu == null || floodedCpu[thiefCpu.x][thiefCpu.y]) {
            passTurnToPlayer();
            return;
        }

        int chosen = getBestCpuMove();
        if (chosen >= 0) {
            floodColorCpu(chosen);
            movesTakenCpu++;
            cpuMovesLabel.setText("Moves: " + movesTakenCpu);
            recomputeGreedyToThiefCpu();
            cpuBoardPanel.repaint();

            recordFullSnapshot("CPU");

            boolean levelWon = checkLevelWin(false);

            if (!levelWon && !gameEnded) {
                passTurnToPlayer();
            }
        } else {
            passTurnToPlayer();
        }
    }

    int getBestCpuMove() {
        int currentColor = gridCpu[0][0];
        int bestColor = -1;
        int bestGreedyAfter = Integer.MAX_VALUE;
        int bestArea = -1;

        for (int c = 0; c < numColors; c++) {
            if (c == currentColor) continue;

            int[][] g = new int[n][n];
            boolean[][] f = new boolean[n][n];
            boolean[][] obs = new boolean[n][n];

            for (int i = 0; i < n; i++) {
                g[i] = Arrays.copyOf(gridCpu[i], n);
                f[i] = Arrays.copyOf(floodedCpu[i], n);
                obs[i] = Arrays.copyOf(obstacleCpu[i], n);
            }

            applyColorToCopy(g, f, obs, c);

            // immediate win if thief flooded
            if (thiefCpu != null && f[thiefCpu.x][thiefCpu.y]) {
                return c;
            }

            // greedy estimate: minimal color changes to thief from this state
            int greedyAfter = computeGreedyMinToThief(g, f, obs, thiefCpu);
            int area = countFlooded(f);

            if (greedyAfter < bestGreedyAfter ||
                    (greedyAfter == bestGreedyAfter && area > bestArea)) {
                bestGreedyAfter = greedyAfter;
                bestColor = c;
                bestArea = area;
            }
        }

        if (bestColor != -1) return bestColor;
        // fallback: just change color
        return (currentColor + 1) % numColors;
    }


    int countFlooded(boolean[][] f) {
        int a = 0;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (f[i][j]) a++;
        return a;
    }

    int estimateDistanceToThief(boolean[][] f, boolean[][] obs, Point t) {
        if (t == null || f[t.x][t.y]) return 0;
        boolean[][] visited = new boolean[n][n];
        Queue<Point> q = new LinkedList<>();
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (f[i][j]) {
                    q.add(new Point(i, j));
                    visited[i][j] = true;
                }
        int dist = 0;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int sz = q.size();
            while (sz-- > 0) {
                Point p = q.poll();
                if (p.x == t.x && p.y == t.y) return dist;
                for (int[] d : dirs) {
                    int nx = p.x + d[0], ny = p.y + d[1];
                    if (nx >= 0 && nx < n && ny >= 0 && ny < n && !visited[nx][ny] && !obs[nx][ny]) {
                        visited[nx][ny] = true;
                        q.add(new Point(nx, ny));
                    }
                }
            }
            dist++;
        }
        return Integer.MAX_VALUE / 4;
    }

    // Algorithms
    int computeGreedyMinToThief(int[][] origGrid, boolean[][] origFlooded, boolean[][] origObstacle, Point thiefPoint) {
        int[][] g = new int[n][n];
        boolean[][] f = new boolean[n][n];
        boolean[][] obs = new boolean[n][n];
        for (int i = 0; i < n; i++) {
            g[i] = Arrays.copyOf(origGrid[i], n);
            f[i] = Arrays.copyOf(origFlooded[i], n);
            obs[i] = Arrays.copyOf(origObstacle[i], n);
        }
        if (thiefPoint == null || f[thiefPoint.x][thiefPoint.y]) return 0;
        int moves = 0, cap = n * n;
        while (!f[thiefPoint.x][thiefPoint.y] && moves < cap) {
            int bestC = -1;
            int bestDist = Integer.MAX_VALUE;
            int bestGain = -1;
            for (int c = 0; c < numColors; c++) {
                if (c == g[0][0]) continue;
                int[][] gcopy = new int[n][n];
                boolean[][] fcopy = new boolean[n][n];
                boolean[][] ocopy = new boolean[n][n];
                for (int i = 0; i < n; i++) {
                    gcopy[i] = Arrays.copyOf(g[i], n);
                    fcopy[i] = Arrays.copyOf(f[i], n);
                    ocopy[i] = Arrays.copyOf(obs[i], n);
                }
                int gain = estimateGainIfColor(gcopy, fcopy, ocopy, c);
                // Even if gain == 0, a color change may reduce the distance to the thief; consider all colors
                applyColorToCopy(gcopy, fcopy, ocopy, c);
                int dist = estimateColorChangeDistance(gcopy, fcopy, ocopy, thiefPoint);
                if (dist < bestDist || (dist == bestDist && gain > bestGain)) {
                    bestDist = dist;
                    bestC = c;
                    bestGain = gain;
                }
            }
            if (bestC == -1) break;
            applyColorToCopy(g, f, obs, bestC);
            moves++;
        }
        return !f[thiefPoint.x][thiefPoint.y] ? Integer.MAX_VALUE / 4 : moves;
    }

    int estimateColorChangeDistance(int[][] g, boolean[][] f, boolean[][] obs, Point thiefPoint) {
        int INF = Integer.MAX_VALUE / 4;
        int[][] dist = new int[n][n];
        for (int i = 0; i < n; i++) Arrays.fill(dist[i], INF);
        Deque<Point> dq = new ArrayDeque<>();
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (f[i][j]) {
                    dist[i][j] = 0;
                    dq.addLast(new Point(i, j));
                }
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!dq.isEmpty()) {
            Point p = dq.pollFirst();
            if (p.x == thiefPoint.x && p.y == thiefPoint.y) return dist[p.x][p.y];
            for (int[] d : dirs) {
                int nx = p.x + d[0], ny = p.y + d[1];
                if (nx < 0 || nx >= n || ny < 0 || ny >= n) continue;
                if (obs[nx][ny]) continue;
                int w = (g[nx][ny] == g[p.x][p.y]) ? 0 : 1;
                if (dist[p.x][p.y] + w < dist[nx][ny]) {
                    dist[nx][ny] = dist[p.x][p.y] + w;
                    if (w == 0) dq.addFirst(new Point(nx, ny));
                    else dq.addLast(new Point(nx, ny));
                }
            }
        }
        return INF;
    }

    int estimateGainIfColor(int[][] g, boolean[][] f, boolean[][] obs, int color) {
        boolean[][] visited = new boolean[n][n];
        Queue<Point> q = new LinkedList<>();
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (f[i][j]) {
                    q.add(new Point(i, j));
                    visited[i][j] = true;
                }
        int newFlooded = 0;
        while (!q.isEmpty()) {
            Point p = q.poll();
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = p.x + d[0], ny = p.y + d[1];
                if (nx >= 0 && nx < n && ny >= 0 && ny < n && !visited[nx][ny]) {
                    if (obs[nx][ny]) continue;
                    if (g[nx][ny] == color) {
                        visited[nx][ny] = true;
                        newFlooded++;
                        q.add(new Point(nx, ny));
                    }
                }
            }
        }
        return newFlooded;
    }

    void applyColorToCopy(int[][] g, boolean[][] f, boolean[][] obs, int color) {
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (f[i][j]) g[i][j] = color;
        Queue<Point> q = new LinkedList<>();
        boolean[][] vis = new boolean[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                if (f[i][j]) {
                    q.add(new Point(i, j));
                    vis[i][j] = true;
                }
        while (!q.isEmpty()) {
            Point p = q.poll();
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = p.x + d[0], ny = p.y + d[1];
                if (nx >= 0 && nx < n && ny >= 0 && ny < n && !vis[nx][ny]) {
                    if (obs[nx][ny]) continue;
                    if (g[nx][ny] == color) {
                        f[nx][ny] = true;
                        vis[nx][ny] = true;
                        q.add(new Point(nx, ny));
                    }
                }
            }
        }
    }

    void recomputeGreedyToThief() {
        greedyMinToThief = computeGreedyMinToThief(grid, flooded, obstacle, thief);
        minMovesLabel.setText("Min Moves: " + formatGreedyMin(greedyMinToThief));
        updateWinProbabilities();
    }

    void recomputeGreedyToThiefCpu() {
        greedyMinToThiefCpu = computeGreedyMinToThief(gridCpu, floodedCpu, obstacleCpu, thiefCpu);
        cpuMinMovesLabel.setText("Min Moves: " + formatGreedyMin(greedyMinToThiefCpu));
        updateWinProbabilities();
    }

    void computeAllowedMoves() {
        // Allowed moves = min moves (at round start) + 5
        allowedMoves = playerStartGreedy + 5;
        if (allowedMoves < 1) allowedMoves = 1; // fallback
        allowedLabel.setText("Allowed: " + allowedMoves);
        updateWinProbabilities();
    }

    void computeAllowedMovesCpu() {
        // Mirror player's allowed moves: min moves + 5
        allowedMovesCpu = cpuStartGreedy + 5;
        if (allowedMovesCpu < 1) allowedMovesCpu = 1;
        cpuAllowedLabel.setText("Allowed: " + allowedMovesCpu);
        updateWinProbabilities();
    }

    String formatGreedyMin(int moves) {
        return moves >= 100 ? "Unreachable" : "" + moves;
    }

    void updateLabels() {
        scoreLabel.setText(playerName + " Score: " + score);
        movesLabel.setText("Moves: " + movesTaken);
        winsLabel.setText("LEVEL WINS: " + playerLevelWins);

        cpuScoreLabel.setText("Bot Score: " + scoreCpu);
        cpuMovesLabel.setText("Moves: " + movesTakenCpu);
        cpuWinsLabel.setText("LEVEL WINS: " + botLevelWins);

        levelDisplayLabel.setText("LEVEL: " + currentLevel + " / " + MAX_LEVELS + "  ");
        updateUndoLabel();
        updateShuffleLabel();
        updateHintsLabel();
        updateWinProbabilities();
    }

    void updateUndoLabel() {
        if (undoLeftLabel != null) undoLeftLabel.setText("Undo left: " + undoLeft);
    }

    void updateShuffleLabel() {
        if (shuffleLeftLabel != null) shuffleLeftLabel.setText("Shuffle left: " + shuffleLeft);
    }

    void updateHintsLabel() {
        if (hintsLeftLabel != null) hintsLeftLabel.setText("Hints left: " + hintsLeft);
    }

    // Visual cue: briefly highlight the player's score label (used for penalties)
    void flashScoreLabel(Color flashColor, int durationMs) {
        if (scoreLabel == null) return;
        if (scoreFlashTimer != null && scoreFlashTimer.isRunning()) scoreFlashTimer.stop();
        final Color origFg = scoreLabelOriginalForeground != null ? scoreLabelOriginalForeground : scoreLabel.getForeground();
        final Border origB = scoreLabelOriginalBorder != null ? scoreLabelOriginalBorder : scoreLabel.getBorder();

        scoreLabel.setForeground(flashColor);
        scoreLabel.setBorder(BorderFactory.createLineBorder(flashColor, 3));

        scoreFlashTimer = new javax.swing.Timer(durationMs, ev -> {
            scoreLabel.setForeground(origFg);
            scoreLabel.setBorder(origB);
            ((javax.swing.Timer) ev.getSource()).stop();
        });
        scoreFlashTimer.setRepeats(false);
        scoreFlashTimer.start();
    }

    void updateWinProbabilities() {
        double pRaw = computeWinProbability(true);
        double qRaw = computeWinProbability(false);
        double sum = Math.max(1e-6, pRaw + qRaw);
        double p = pRaw / sum;
        double q = 1.0 - p;

        // Compute move-based percentages (user moves vs bot moves) and display alongside model probability
        int[] movePct = moveBasedPercentages(movesTaken, movesTakenCpu);

        if (playerProbLabel != null) playerProbLabel.setText(String.format("Win%%: %d%% (Mv:%d%%)", (int) (p * 100), movePct[0]));
        if (cpuProbLabel != null) cpuProbLabel.setText(String.format("Win%%: %d%% (Mv:%d%%)", (int) (q * 100), movePct[1]));
        adjustTurnTimeByProbability(p);
    }

    void adjustTurnTimeByProbability(double playerProb) {
    }

    /**
     * Compute move-based probabilities for user and bot given their move counts.
     * Returns an int[2] {userPercent, botPercent} summing to 100.
     * If both counts are zero, returns 50/50.
     */
    int[] moveBasedPercentages(int userMoves, int botMoves) {
        int u = Math.max(0, userMoves);
        int b = Math.max(0, botMoves);
        if (u == 0 && b == 0) return new int[]{50, 50};
        double total = (double) (u + b);
        int userPct = (int) Math.round((u / total) * 100.0);
        // Ensure sum to 100 (rounding can make it off by 1)
        int botPct = 100 - userPct;
        return new int[]{userPct, botPct};
    }

    int computeFloodDistanceToThief(boolean isPlayer) {
        return estimateColorChangeDistance(
                isPlayer ? grid : gridCpu,
                isPlayer ? flooded : floodedCpu,
                isPlayer ? obstacle : obstacleCpu,
                isPlayer ? thief : thiefCpu
        );
    }

    // NEW: probability based on minimal moves, not total flood
    double computeWinProbability(boolean isPlayer) {
        int allowedMv;
        int moves;
        int greedyStart;
        int greedyCurrent;

        if (isPlayer) {
            allowedMv = allowedMoves;
            moves = movesTaken;
            greedyStart = playerStartGreedy;
            greedyCurrent = greedyMinToThief;
        } else {
            allowedMv = allowedMovesCpu;
            moves = movesTakenCpu;
            greedyStart = cpuStartGreedy;
            greedyCurrent = greedyMinToThiefCpu;
        }

        if (greedyCurrent == 0) return isPlayer ? 0.99 : 0.01;
        if (greedyCurrent >= Integer.MAX_VALUE / 4) return isPlayer ? 0.1 : 0.9;

        if (greedyStart <= 0 || greedyStart >= Integer.MAX_VALUE / 4) {
            greedyStart = n * 2;
        }

        int remainingMoves = Math.max(0, allowedMv - moves);
        double ratioMovesVsGreedy = (double) remainingMoves / (double) greedyCurrent;

        double progress = 1.0 - (double) greedyCurrent / (double) greedyStart;
        progress = Math.max(0.0, Math.min(1.0, progress));

        double pRaw = 0.6 * progress + 0.4 * Math.min(2.0, ratioMovesVsGreedy) / 2.0;
        pRaw = Math.max(0.1, Math.min(0.9, pRaw));

        return pRaw;
    }

    // Scoring & Win Logic
    boolean checkLevelWin(boolean isPlayer) {
        boolean won = false;
        if (isPlayer) {
            if (thief != null && flooded[thief.x][thief.y]) {
                won = true;
                playerLevelWins++;
                int baseReward = BASE_WIN_SCORE;
                int performanceBonus = computeReward(movesTaken, playerStartGreedy);
                score += (baseReward + performanceBonus);
                JOptionPane.showMessageDialog(this,
                        playerName + " won Level " + currentLevel + "!\nPoints: " + (baseReward + performanceBonus));
            }
        } else {
            if (thiefCpu != null && floodedCpu[thiefCpu.x][thiefCpu.y]) {
                won = true;
                botLevelWins++;
                int baseReward = BASE_WIN_SCORE;
                int performanceBonus = computeReward(movesTakenCpu, cpuStartGreedy);
                scoreCpu += (baseReward + performanceBonus);
                JOptionPane.showMessageDialog(this,
                        "Bot won Level " + currentLevel + "!\nPoints: " + (baseReward + performanceBonus));
            }
        }

        if (won) {
            endLevel();
            return true;
        }
        return false;
    }

    void endLevel() {
    	replayHistory.clear();
        if (currentLevel >= MAX_LEVELS) {
            showFinalGameWinner();
        } else {
            currentLevel++;
            startNewRound();
        }
    }

    void showFinalGameWinner() {
        gameEnded = true;
        setControlsEnabled(false);

        String msg;
        if (score > scoreCpu)
            msg = playerName.toUpperCase() + " WINS THE MATCH!";
        else if (scoreCpu > score)
            msg = "BOT WINS THE MATCH!";
        else
            msg = "IT'S A TIE!";

        msg += "\n\nFinal Standings:\n" +
                playerName + " Total Score: " + score + " (Levels Won: " + playerLevelWins + ")\n" +
                "Bot Total Score: " + scoreCpu + " (Levels Won: " + botLevelWins + ")";

        JOptionPane.showMessageDialog(this, msg, "Game Over", JOptionPane.INFORMATION_MESSAGE);

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Another game?",
                "Play Again",
                JOptionPane.YES_NO_OPTION
        );

        if (choice == JOptionPane.YES_OPTION) {
            restartFullGame();
        } else {
            System.exit(0);
        }
    }

    void restartFullGame() {
        gameEnded = false;
        currentLevel = 1;
        playerLevelWins = 0;
        botLevelWins = 0;
        score = 0;
        scoreCpu = 0;

        askCpuDifficulty();

        playerStartsThisGame = true;
        isPlayerTurn = true;
        
        // remainingSeconds will be set when the first turn starts

        thief = null;
        thiefCpu = null;
        initRoundState(true);
        initRoundState(false);

        movesTaken = 0;
        undoStack.clear();
        replayHistory.clear();
        recomputeGreedyToThief();
        playerStartGreedy = greedyMinToThief;
        // Keep min moves same for both sides
        cpuStartGreedy = playerStartGreedy;
        greedyMinToThiefCpu = greedyMinToThief;
        cpuMinMovesLabel.setText("Min Moves: " + formatGreedyMin(greedyMinToThiefCpu));

        computeAllowedMoves();
        computeAllowedMovesCpu();

        movesTakenCpu = 0;
        recomputeGreedyToThiefCpu();
        // Keep cpuStartGreedy unchanged
        computeAllowedMovesCpu();

        updateLabels();
        playerBoardPanel.repaint();
        cpuBoardPanel.repaint();

        if (playerStartsThisGame) {
            passTurnToPlayer();
        } else {
            passTurnToCpu();
        }

        // Start the per-turn timer immediately for the newly started round
        if (isPlayerTurn && !gameEnded && !inChallengeMode) {
            startTurnTimer();
        }
    }

    int computeReward(int actualMoves, int startGreedy) {
        if (startGreedy <= 0) startGreedy = 1;
        int diff = actualMoves - startGreedy;
        if (diff <= 0) {
            return 100 + (Math.abs(diff) * 25);
        } else {
            return Math.max(10, 100 - (diff * 10));
        }
    }

    void startNewRound() {
        thief = null;
        thiefCpu = null;
        
        setPerRoundLimitsForDifficulty();
        // remainingSeconds is set per turn when a player receives the turn

        initRoundState(true);
        initRoundState(false);

        movesTaken = 0;
        undoStack.clear();
        redoStack.clear();
        updateUndoButton();
        recomputeGreedyToThief();
        playerStartGreedy = greedyMinToThief;
        // Keep min moves same for both sides at round start
        cpuStartGreedy = playerStartGreedy;
        greedyMinToThiefCpu = greedyMinToThief;
        cpuMinMovesLabel.setText("Min Moves: " + formatGreedyMin(greedyMinToThiefCpu));

        computeAllowedMoves();
        computeAllowedMovesCpu();

        setPerRoundLimitsForDifficulty();

        movesTakenCpu = 0;
        recomputeGreedyToThiefCpu();
        // Do not override cpuStartGreedy here - keep as player's start greedy
        computeAllowedMovesCpu();

        playerBoardPanel.repaint();
        cpuBoardPanel.repaint();
        updateLabels();

        if (playerStartsThisGame) {
            passTurnToPlayer();
        } else {
            passTurnToCpu();
        }

        // Start the per-turn timer immediately for the newly started round
        if (isPlayerTurn && !gameEnded && !inChallengeMode) {
            startTurnTimer();
        }
    }

    // Challenge logic
    void askChallengeQuestion() {
        if (!isPlayerTurn) return;
        inChallengeMode = true;
        stopTurnTimer();
        challengeRemainingSeconds = challengeTimeSeconds;

        Question q = questionBank.get(rand.nextInt(questionBank.size()));
        JDialog challengeDialog = new JDialog(this, "Challenge Question", true);
        challengeDialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        challengeDialog.setLayout(new FlowLayout());

        JLabel questionLabel = new JLabel("<html>" + q.question + "<br>Time: " + challengeTimeSeconds + "s</html>");
        JTextField answerField = new JTextField(20);
        JButton submitBtn = new JButton("Submit");
        JLabel localTimerLabel = new JLabel(challengeTimeSeconds + "s");

        challengeDialog.add(questionLabel);
        challengeDialog.add(new JLabel("Answer:"));
        challengeDialog.add(answerField);
        challengeDialog.add(localTimerLabel);
        challengeDialog.add(submitBtn);

        final String[] userAnswer = {null};
        final boolean[] timedOut = {false};

        javax.swing.Timer challengeCountdown = new javax.swing.Timer(1000, null);
        challengeCountdown.addActionListener(e -> {
            challengeRemainingSeconds--;
            localTimerLabel.setText(challengeRemainingSeconds + "s");
            if (challengeRemainingSeconds <= 0) {
                timedOut[0] = true;
                challengeCountdown.stop();
                challengeDialog.dispose();
            }
        });
        challengeCountdown.start();

        submitBtn.addActionListener(e -> {
            userAnswer[0] = answerField.getText();
            challengeCountdown.stop();
            challengeDialog.dispose();
        });

        challengeDialog.setSize(400, 150);
        challengeDialog.setLocationRelativeTo(this);
        challengeDialog.setVisible(true);

        boolean isCorrect = false;
        if (!timedOut[0] && userAnswer[0] != null && userAnswer[0].trim().equalsIgnoreCase(q.answer.trim())) {
            isCorrect = true;
        }

        if (timedOut[0]) {
            JOptionPane.showMessageDialog(this, "Time's up! Treated as wrong answer.");
            isCorrect = false;
        }

        if (isCorrect) {
            allowedMoves += 5;
            score += 10;
            JOptionPane.showMessageDialog(this, "Correct! +5 Allowed Moves, +10 Points.");
            allowedLabel.setText("Allowed: " + allowedMoves);
        } else {
            // Deduct points even if it takes score negative
            score -= 10;
            // Visual flash so player notices the penalty
            flashScoreLabel(Color.RED, 700);
            placePenaltyObstacleNearFlood();
            playerBoardPanel.repaint();
            recomputeGreedyToThief();
            JOptionPane.showMessageDialog(this, "Wrong! -10 pts & Obstacle added to your board.");
        }
        updateLabels();
        inChallengeMode = false;

        // If still player's turn after the challenge, restart the per-turn timer
        if (isPlayerTurn && !gameEnded) {
            startTurnTimer();
        }

    }

    void placePenaltyObstacleNearFlood() {
        List<Point> candidates = new ArrayList<>();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        
        // Penalty count depends on difficulty: EASY=1, MEDIUM=1, HARD=2
        int penaltyCount = (cpuDifficulty == Difficulty.HARD) ? 2 : 1;


        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (flooded[i][j] || obstacle[i][j] || (i == 0 && j == 0) ||
                        (thief != null && i == thief.x && j == thief.y)) {
                    continue;
                }

                boolean adjToFlood = false;
                for (int[] d : dirs) {
                    int ni = i + d[0], nj = j + d[1];
                    if (ni >= 0 && ni < n && nj >= 0 && nj < n && flooded[ni][nj]) {
                        adjToFlood = true;
                        break;
                    }
                }

                if (adjToFlood) {
                    candidates.add(new Point(i, j));
                }
            }
        }

        if (!candidates.isEmpty()) {
            pushSnapshot();
            int placed = 0;
            while (placed < penaltyCount && !candidates.isEmpty()) {
                Point p = candidates.remove(rand.nextInt(candidates.size()));
                obstacle[p.x][p.y] = true;
                placed++;
            }
            if (placed > 0) {
                recordFullSnapshot("PenaltyObstacle x" + placed);
            }
        }
    }

    // Undo & Shuffle helpers
    void complexShuffleRemaining(int[][] g, boolean[][] f, int[][] s) {
        minimizedShuffleRemaining(g, f, obstacle);
    }

    void resetRoundKeepScore() {
        movesTaken = 0;
        undoStack.clear();
        redoStack.clear();
        updateUndoButton();
        updateRedoButton();
        recomputeGreedyToThief();
        computeAllowedMoves();
        updateLabels();
        setPerRoundLimitsForDifficulty();
    }

    void pushSnapshot() {
        if (undoStack.size() >= UNDO_LIMIT) undoStack.removeLast();
        undoStack.push(createSnapshot());
        redoStack.clear();
        updateUndoButton();
        updateRedoButton();
    }

    void performUndo() {
        if (undoStack.isEmpty() || !isPlayerTurn) return;
        if (undoLeft <= 0) {
            JOptionPane.showMessageDialog(this, "No undos left this round.");
            return;
        }
        redoStack.push(createSnapshot());
        restoreSnapshot(undoStack.pop());
        undoLeft--;
        updateUndoLabel();
        recomputeGreedyToThief();
        playerBoardPanel.repaint();
        updateUndoButton();
        updateRedoButton();
    }

    void performRedo() {
        if (redoStack.isEmpty() || !isPlayerTurn) return;
        if (undoStack.size() >= UNDO_LIMIT) undoStack.removeLast();
        undoStack.push(createSnapshot());
        restoreSnapshot(redoStack.pop());
        recomputeGreedyToThief();
        playerBoardPanel.repaint();
        updateUndoButton();
        updateRedoButton();
    }

    void updateRedoButton() {
        redoBtn.setEnabled(isPlayerTurn && !redoStack.isEmpty());
    }

    void updateUndoButton() {
        undoBtn.setEnabled(isPlayerTurn && !undoStack.isEmpty() && undoLeft > 0);
    }

    GameSnapshot createSnapshot() {
        int[][] g = new int[n][];
        boolean[][] f = new boolean[n][];
        boolean[][] o = new boolean[n][];
        for (int i = 0; i < n; i++) {
            g[i] = Arrays.copyOf(grid[i], n);
            f[i] = Arrays.copyOf(flooded[i], n);
            o[i] = Arrays.copyOf(obstacle[i], n);
        }
        return new GameSnapshot(g, f, o, movesTaken, score, allowedMoves);
    }

    void restoreSnapshot(GameSnapshot s) {
        for (int i = 0; i < n; i++) {
            grid[i] = Arrays.copyOf(s.grid[i], n);
            flooded[i] = Arrays.copyOf(s.flooded[i], n);
            obstacle[i] = Arrays.copyOf(s.obstacle[i], n);
        }
        movesTaken = s.movesTaken;
        score = s.score;
        allowedMoves = s.allowedMoves;
        updateLabels();
    }

    static class GameSnapshot {
        int[][] grid;
        boolean[][] flooded;
        boolean[][] obstacle;
        int movesTaken, score, allowedMoves;

        GameSnapshot(int[][] g, boolean[][] f, boolean[][] o, int m, int s, int am) {
            grid = g;
            flooded = f;
            obstacle = o;
            movesTaken = m;
            score = s;
            allowedMoves = am;
        }
    }

    // New refined hint
    void showHint() {
        if (!isPlayerTurn) return;
        if (hintsLeft <= 0) {
            JOptionPane.showMessageDialog(this, "No hints remaining!");
            return;
        }

        int best = -1;
        int bestScore = Integer.MIN_VALUE;

        for (int c = 0; c < numColors; c++) {
            if (c == grid[0][0]) continue;

            int gain = estimateGainIfColor(grid, flooded, obstacle, c);
            if (gain <= 0) continue;

            int[][] gcopy = new int[n][n];
            boolean[][] fcopy = new boolean[n][n];
            boolean[][] ocopy = new boolean[n][n];
            for (int i = 0; i < n; i++) {
                gcopy[i] = Arrays.copyOf(grid[i], n);
                fcopy[i] = Arrays.copyOf(flooded[i], n);
                ocopy[i] = Arrays.copyOf(obstacle[i], n);
            }
            applyColorToCopy(gcopy, fcopy, ocopy, c);

            int distAfter = computeGreedyMinToThief(gcopy, fcopy, ocopy, thief);
            int distBefore = greedyMinToThief;

            int reduction = (distBefore >= Integer.MAX_VALUE / 4) ? 0 : (distBefore - distAfter);
            int score = reduction * 200 + gain * 5;

            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }

        if (best != -1) {
            hintsLeft--;
            updateHintsLabel();

            JButton btn = colorButtons[best];
            Border orig = btn.getBorder();
            btn.setBorder(BorderFactory.createLineBorder(Color.YELLOW, 5));

            javax.swing.Timer flashTimer = new javax.swing.Timer(500, null);
            flashTimer.setRepeats(false);
            flashTimer.addActionListener(e -> btn.setBorder(orig));
            flashTimer.start();
        } else {
            JOptionPane.showMessageDialog(this, "No good hint available from current position.");
        }
    }

    void checkLossCondition() {
        if (movesTaken < allowedMoves) return;

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Out of moves! Try challenge for +5?",
                "Out of Moves",
                JOptionPane.YES_NO_OPTION
        );

        if (choice == JOptionPane.YES_OPTION) {
            askChallengeQuestion();
        } else {
            botLevelWins++;
            scoreCpu += BASE_WIN_SCORE;
            JOptionPane.showMessageDialog(this, "Round Forfeited. Bot wins level.");
            endLevel();
        }
    }

    void initMenuBar() {
        JMenuBar mb = new JMenuBar();
        JMenu m = new JMenu("Game");
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> System.exit(0));
        m.add(exit);
        mb.add(m);
        setJMenuBar(mb);
    }

    void loadHighScores() {
    }

    void recordHighScore(int s) {
    }

    static class Question {
        String question, answer;

        Question(String q, String a) {
            question = q;
            answer = a;
        }
    }

    // Replay
    static class FullSnapshot {
        int[][] gridA;
        boolean[][] floodedA;
        boolean[][] obstacleA;
        Point thiefA;
        int movesA;
        int scoreA;
        int allowedA;

        int[][] gridB;
        boolean[][] floodedB;
        boolean[][] obstacleB;
        Point thiefB;
        int movesB;
        int scoreB;
        int allowedB;

        String tag;

        FullSnapshot(int[][] gridA, boolean[][] floodedA, boolean[][] obstacleA, Point thiefA, int movesA, int scoreA, int allowedA,
                     int[][] gridB, boolean[][] floodedB, boolean[][] obstacleB, Point thiefB, int movesB, int scoreB, int allowedB, String tag) {
            this.gridA = gridA;
            this.floodedA = floodedA;
            this.obstacleA = obstacleA;
            this.thiefA = thiefA;
            this.movesA = movesA;
            this.scoreA = scoreA;
            this.allowedA = allowedA;

            this.gridB = gridB;
            this.floodedB = floodedB;
            this.obstacleB = obstacleB;
            this.thiefB = thiefB;
            this.movesB = movesB;
            this.scoreB = scoreB;
            this.allowedB = allowedB;

            this.tag = tag;
        }
    }

    void recordFullSnapshot(String tag) {
    	if(gameEnded) return;
    	
        try {
            int[][] gA = new int[n][n];
            boolean[][] fA = new boolean[n][n];
            boolean[][] oA = new boolean[n][n];
            for (int i = 0; i < n; i++) {
                gA[i] = Arrays.copyOf(grid[i], n);
                fA[i] = Arrays.copyOf(flooded[i], n);
                oA[i] = Arrays.copyOf(obstacle[i], n);
            }
            Point tA = thief == null ? null : new Point(thief.x, thief.y);

            int[][] gB = new int[n][n];
            boolean[][] fB = new boolean[n][n];
            boolean[][] oB = new boolean[n][n];
            for (int i = 0; i < n; i++) {
                gB[i] = Arrays.copyOf(gridCpu[i], n);
                fB[i] = Arrays.copyOf(floodedCpu[i], n);
                oB[i] = Arrays.copyOf(obstacleCpu[i], n);
            }
            Point tB = thiefCpu == null ? null : new Point(thiefCpu.x, thiefCpu.y);

            FullSnapshot fs = new FullSnapshot(gA, fA, oA, tA, movesTaken, score, allowedMoves,
                    gB, fB, oB, tB, movesTakenCpu, scoreCpu, allowedMovesCpu, tag);
            replayHistory.add(fs);
        } catch (Throwable ignore) {
        }
    }

    void replayLastRound() {
        if (replayHistory.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No replay data available for the current round.");
            return;
        }
        setControlsEnabled(false);
        stopTurnTimer();
        int savedRemainingSeconds = remainingSeconds;

        new Thread(() -> {
            try {
                for (FullSnapshot fs : replayHistory) {
                    SwingUtilities.invokeLater(() -> {
                        for (int i = 0; i < n; i++) {
                            grid[i] = Arrays.copyOf(fs.gridA[i], n);
                            flooded[i] = Arrays.copyOf(fs.floodedA[i], n);
                            obstacle[i] = Arrays.copyOf(fs.obstacleA[i], n);

                            gridCpu[i] = Arrays.copyOf(fs.gridB[i], n);
                            floodedCpu[i] = Arrays.copyOf(fs.floodedB[i], n);
                            obstacleCpu[i] = Arrays.copyOf(fs.obstacleB[i], n);
                        }
                        thief = fs.thiefA == null ? null : new Point(fs.thiefA.x, fs.thiefA.y);
                        thiefCpu = fs.thiefB == null ? null : new Point(fs.thiefB.x, fs.thiefB.y);
                        movesLabel.setText("Moves: " + fs.movesA);
                        cpuMovesLabel.setText("Moves: " + fs.movesB);
                        playerBoardPanel.repaint();
                        cpuBoardPanel.repaint();
                        statusLabel.setText("REPLAY: " + fs.tag);
                    });
                    Thread.sleep(600);
                }
            } catch (InterruptedException e) {
            } finally {
                SwingUtilities.invokeLater(() -> {
                    recomputeGreedyToThief();
                    recomputeGreedyToThiefCpu();
                    updateLabels();
                    passTurnToPlayer();
                    JOptionPane.showMessageDialog(this, "Replay ended. Timer resumed.");
                    remainingSeconds = savedRemainingSeconds;
                    startTurnTimerFromRemaining(remainingSeconds);
                });
            }
        }).start();
    }

    void startTurnTimerFromRemaining(int seconds) {
        stopTurnTimer();
        remainingSeconds = Math.max(0, Math.min(seconds, turnTimeSeconds));
        updateTimerLabel();
        countdownTimer = new javax.swing.Timer(1000, e -> {
            remainingSeconds--;
            updateTimerLabel();
            if (remainingSeconds <= 0) {
                ((javax.swing.Timer) e.getSource()).stop();
                if (isPlayerTurn && !gameEnded) {
                    movesTaken++;
                    // Deduct score even if it goes negative
                    score -= 5;
                    // Visual flash to highlight timeout penalty
                    flashScoreLabel(Color.RED, 700);
                    updateLabels();
                    playerBoardPanel.repaint();
                    playerBoardPanel.repaint();
                    recordFullSnapshot("Timeout");
                    JOptionPane.showMessageDialog(this, "Time's up! You lost a move and -5 points.");
                    if (!gameEnded) passTurnToCpu();
                }
            }
        });
        countdownTimer.setRepeats(true);
        countdownTimer.start();
    }

    int countFlooded(int[][] g, boolean[][] f) {
        int c = 0;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (f[i][j]) c++;
        return c;
    }

    // Timer handling
    void startTurnTimer() {

        stopTurnTimer();

        // Reset timer at the start of each turn to the per-difficulty value
        remainingSeconds = turnTimeSeconds;

        updateTimerLabel();

        countdownTimer = new javax.swing.Timer(1000, e -> {
            remainingSeconds--;
            updateTimerLabel();

            if (remainingSeconds <= 0) {
                ((javax.swing.Timer) e.getSource()).stop();

                if (isPlayerTurn && !gameEnded) {
                    // Timeout penalty: lose a move and -5 points (deduct even if score is zero)
                    movesTaken++;
                    score -= 5;
                    // Visual flash to highlight timeout penalty
                    flashScoreLabel(Color.RED, 700);
                    updateLabels();
                    playerBoardPanel.repaint();
                    recordFullSnapshot("Timeout");
                    JOptionPane.showMessageDialog(this, "Time's up! You lost a move and -5 points.");
                    if (!gameEnded) passTurnToCpu();
                }
            }
        });

        countdownTimer.setRepeats(true);
        countdownTimer.start();
    }


    void stopTurnTimer() {
        if (countdownTimer != null && countdownTimer.isRunning()) countdownTimer.stop();
        timerLabel.setText("");
    }

    void updateTimerLabel() {
        if (timerLabel != null) {
            if (inChallengeMode) {
                timerLabel.setText("Challenge: " + challengeRemainingSeconds + "s");
            } else {
                timerLabel.setText("Time: " + remainingSeconds + "s");
            }
        }
    }

    void startChallengeTimer() {
        stopChallengeTimer();
        challengeRemainingSeconds = challengeTimeSeconds;
        challengeTimer = new javax.swing.Timer(1000, e -> {
            challengeRemainingSeconds--;
            updateTimerLabel();
            if (challengeRemainingSeconds <= 0) {
                ((javax.swing.Timer) e.getSource()).stop();
            }
        });
        challengeTimer.setRepeats(true);
        challengeTimer.start();
        updateTimerLabel();
    }

    void stopChallengeTimer() {
        if (challengeTimer != null && challengeTimer.isRunning()) challengeTimer.stop();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(FloodFrenzy::new);
    }
}

