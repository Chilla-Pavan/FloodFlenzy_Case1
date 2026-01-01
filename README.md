# FloodFlenzy_Case1
Flood Frenzy is a turn-based, competitive 13×13 flood-fill strategy game that models human player against an intelligent CPU bot to study decision-making under dynamic constraints. The game is built in Java with a Swing-based GUI, offering an interactive and visually clear grid-based environment.

The core idea is to capture a  “thief” on a 2D grid modeled as an undirected graph, where each cell is a node and orthogonal neighbors are connected by edges. On each turn, the player selects a color to expand their territory via a flood-fill process, while the target adapts using a greedy shortest-path strategy under limited moves, dynamic obstacles, and time pressure.


