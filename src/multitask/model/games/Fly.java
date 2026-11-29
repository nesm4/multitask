package multitask.model.games;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.github.forax.zen.KeyboardEvent.Key;

import multitask.controller.Input;
import multitask.model.Game;

/**
 * Mini-jeu de vol : le joueur maintient la touche Espace pour accélérer vers le
 * haut et la relâche pour retomber, afin d'éviter des barres verticales qui
 * arrivent de la droite.
 *
 * </p>
 */
public final class Fly implements Game {

  /** Largeur de l'aire de jeu dans les coordonnées du modèle. */
  public static final double WIDTH = 100;
  /** Hauteur de l'aire de jeu dans les coordonnées du modèle (zéro en bas). */
  public static final double HEIGHT = 100;
  /** Abscisse fixe du joueur dans les coordonnées du modèle. */
  public static final double PLAYER_X = 20;
  /** Rayon du joueur dans les coordonnées du modèle. */
  public static final double PLAYER_RADIUS = 3;
  /** Largeur d'une barre dans les coordonnées du modèle. */
  public static final double OBSTACLE_WIDTH = 3;
  /** Valeur absolue maximale de la vitesse verticale du joueur. */
  public static final double MAX_VERTICAL_SPEED = 40;

  /** Accélération vers le haut lorsque Espace est maintenue. */
  private static final double LIFT = 200;
  /** Accélération vers le bas lorsque Espace est relâchée. */
  private static final double GRAVITY = 150;
  /** Vitesse initiale des barres, en unités par seconde. */
  private static final double BASE_SPEED = 30;
  /** Intervalle initial entre deux apparitions de barres, en secondes. */
  private static final double BASE_SPAWN_INTERVAL = 1.4;
  /** Intervalle minimal entre deux apparitions de barres, en secondes. */
  private static final double MIN_SPAWN_INTERVAL = 0.7;
  /** Longueur maximale initiale d'une barre, en unités. */
  private static final double BASE_LENGTH = 20;
  /** Longueur maximale d'une barre, quelle que soit la difficulté. */
  private static final double MAX_LENGTH = 40;

  /**
   * Barre verticale se déplaçant vers la gauche.
   *
   * @param x       abscisse du bord gauche de la barre, dans les coordonnées du
   *                modèle
   * @param centerY ordonnée du centre de la barre
   * @param length  hauteur de la barre
   */
  public record Obstacle(double x, double centerY, double length) {

    /**
     * Crée une barre déplacée vers la gauche.
     *
     * @param dx déplacement à soustraire à la position courante
     * @return nouvelle valeur immuable représentant la barre déplacée
     */
    private Obstacle moveLeft(double dx) {
      return new Obstacle(x - dx, centerY, length);
    }
  }

  /** Altitude du joueur, nulle en bas de l'aire de jeu. */
  private double altitude;
  /** Vitesse verticale du joueur, positive vers le haut. */
  private double verticalSpeed;
  /** Barres présentes dans l'aire de jeu. */
  private final List<Obstacle> obstacles;
  /** Temps restant avant la prochaine apparition d'une barre, en secondes. */
  private double spawnTimer;
  /** Générateur utilisé pour choisir la position et la longueur des barres. */
  private final Random random;

  /** Crée le jeu avec le joueur au milieu, immobile, et aucune barre. */
  public Fly() {
    altitude = HEIGHT / 2;
    verticalSpeed = 0;
    obstacles = new ArrayList<>();
    spawnTimer = 1;
    random = new Random();
    super();
  }

  /**
   * Déplace le joueur, fait apparaître et avance les barres, puis vérifie s'il
   * en touche une.
   *
   * @param dt         durée du pas de simulation, en secondes
   * @param input      état des entrées clavier
   * @param difficulty niveau de difficulté global
   * @return {@code true} tant que le joueur n'a touché aucune barre ;
   *         {@code false} sinon
   * @throws IllegalArgumentException si {@code dt} ou {@code difficulty} est
   *                                  négatif
   * @throws NullPointerException     si {@code input} est {@code null}
   */
  @Override
  public boolean update(double dt, Input input, double difficulty) {
    Game.checkInput(dt, input, difficulty);

    readInput(dt, input);
    moveShip(dt);
    spawnObstacles(dt, difficulty);
    moveObstacles(dt, difficulty);
    return isHit();
  }
  
  private boolean isHit() {
  	if(obstacles.stream().noneMatch(this::hits)) {
  		return true;
  	}
  	return false;
  }
  /**
   * Modifie la vitesse verticale : le joueur accélère vers le haut si Espace
   * est maintenue et vers le bas sinon, sans dépasser la vitesse maximale.
   *
   * @param dt    durée du pas de simulation, en secondes
   * @param input état des entrées clavier
   */
  private void readInput(double dt, Input input) {
    var acceleration = input.isKeyDown(Key.SPACE) ? LIFT : -GRAVITY;
    verticalSpeed = Math.clamp(verticalSpeed + acceleration * dt, -MAX_VERTICAL_SPEED, MAX_VERTICAL_SPEED);
  }

  /**
   * Déplace le joueur selon sa vitesse verticale. Au sol et au plafond, il
   * s'arrête sans perdre.
   *
   * @param dt durée du pas de simulation, en secondes
   */
  private void moveShip(double dt) {
    var newAltitude = altitude + verticalSpeed * dt;
    altitude = Math.clamp(newAltitude, PLAYER_RADIUS, HEIGHT - PLAYER_RADIUS);
    if (altitude != newAltitude) {
      verticalSpeed = 0;
    }
  }

  /**
   * Diminue le compte à rebours et crée une barre à droite de l'aire de jeu
   * lorsqu'il devient négatif. L'intervalle diminue avec la difficulté, sans
   * passer sous son minimum.
   *
   * @param dt         durée du pas de simulation, en secondes
   * @param difficulty niveau de difficulté global
   */
  private void spawnObstacles(double dt, double difficulty) {
    spawnTimer -= dt;
    if (spawnTimer < 0) {
      obstacles.add(newObstacle(difficulty));
      spawnTimer = Math.max(MIN_SPAWN_INTERVAL, BASE_SPAWN_INTERVAL - difficulty * 0.05);
    }
  }

  /**
   * Crée une barre à droite de l'aire de jeu, de longueur et de hauteur
   * aléatoires. La longueur maximale augmente avec la difficulté, sans dépasser
   * {@code MAX_LENGTH}, et la barre reste entièrement dans l'aire de jeu.
   *
   * @param difficulty niveau de difficulté global
   * @return la nouvelle barre
   */
  private Obstacle newObstacle(double difficulty) {
    var maxLength = Math.min(MAX_LENGTH, BASE_LENGTH + difficulty * 2);
    var length = maxLength * (0.5 + random.nextDouble() / 2);
    var centerY = length / 2 + random.nextDouble() * (HEIGHT - length);
    return new Obstacle(WIDTH, centerY, length);
  }

  /**
   * Déplace chaque barre vers la gauche à la vitesse déterminée par la
   * difficulté et retire celles qui sont sorties de l'aire de jeu.
   *
   * @param dt         durée du pas de simulation, en secondes
   * @param difficulty niveau de difficulté global
   */
  private void moveObstacles(double dt, double difficulty) {
    var speed = BASE_SPEED + difficulty * 3;
    obstacles.replaceAll(o -> o.moveLeft(dt * speed));
    obstacles.removeIf(o -> o.x() + OBSTACLE_WIDTH < 0);
  }

  /**
   * Indique si le joueur touche une barre : leurs zones se recouvrent à la fois
   * horizontalement et verticalement.
   *
   * @param obstacle barre à tester
   * @return {@code true} si le joueur touche la barre
   */
  private boolean hits(Obstacle obstacle) {
    var overlapsX = obstacle.x() < PLAYER_X + PLAYER_RADIUS && obstacle.x() + OBSTACLE_WIDTH > PLAYER_X - PLAYER_RADIUS;
    var overlapsY = Math.abs(altitude - obstacle.centerY()) < obstacle.length() / 2 + PLAYER_RADIUS;
    return overlapsX && overlapsY;
  }

  /**
   * Retourne l'altitude actuelle du joueur.
   *
   * @return altitude comprise entre {@code PLAYER_RADIUS} et
   *         {@code HEIGHT - PLAYER_RADIUS}
   */
  public double altitude() {
    return altitude;
  }

  /**
   * Retourne la vitesse verticale actuelle du joueur.
   *
   * @return vitesse comprise entre {@code -MAX_VERTICAL_SPEED} et
   *         {@code MAX_VERTICAL_SPEED}, positive vers le haut
   */
  public double verticalSpeed() {
    return verticalSpeed;
  }

  /**
   * Retourne les barres actuellement présentes.
   *
   * <p>
   * La liste ne peut pas être modifiée par l'appelant, mais elle reflète les
   * modifications effectuées lors des mises à jour suivantes du jeu.
   * </p>
   *
   * @return vue non modifiable de la liste des barres
   */
  public List<Obstacle> obstacles() {
    return Collections.unmodifiableList(obstacles);
  }
}