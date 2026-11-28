package multitask.view.games;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.util.Objects;

import multitask.model.games.Fly;

/**
 * Vue graphique du mini-jeu {@link Fly} : dessine les barres et le joueur, sous
 * la forme d'un triangle incliné selon sa vitesse verticale.
 */
public final class FlyView implements GameView {

  /** Couleur de fond de la zone du mini-jeu. */
  private static final Color BACKGROUND_COLOR = new Color(254, 192, 229);
  /** Couleur du joueur. */
  private static final Color PLAYER_COLOR = new Color(162, 2, 98);
  /** Couleur des barres. */
  private static final Color OBSTACLE_COLOR = new Color(0,0,0);

  /** État du mini-jeu de vol lu pour produire le dessin. */
  private final Fly fly;

  /**
   * Crée une vue associée au mini-jeu fourni.
   *
   * @param fly mini-jeu dont l'état doit être représenté
   * @throws NullPointerException si {@code fly} est {@code null}
   */
  public FlyView(Fly fly) {
    Objects.requireNonNull(fly);
    this.fly = fly;
    super();
  }

  public Color BackgroundColor() {
    return BACKGROUND_COLOR;
  }

  /**
   * Dessine les barres puis le joueur, mis à l'échelle pour tenir dans le
   * rectangle fourni. Le dessin est découpé à la zone pour que les barres
   * partiellement sorties ne débordent pas.
   *
   * @param graphics contexte graphique à utiliser
   * @param area     zone disponible pour le dessin
   * @throws NullPointerException si {@code graphics}, le jeu associé ou
   *                              {@code area} est nul
   */
  @Override
  public void render(Graphics2D graphics, Rectangle area) {
    GameView.checkInput(graphics, fly, area);

    var oldClip = graphics.getClip();
    graphics.clipRect(area.x, area.y, area.width, area.height);
    drawObstacles(graphics, area);
    drawPlayer(graphics, area);
    graphics.setClip(oldClip);
  }

  /**
   * Dessine chaque barre sous la forme d'un rectangle.
   *
   * @param graphics contexte graphique à utiliser
   * @param area     zone disponible pour le dessin
   */
  private void drawObstacles(Graphics2D graphics, Rectangle area) {
    graphics.setColor(OBSTACLE_COLOR);
    for (var obstacle : fly.obstacles()) {
      var x = area.x + (int) (obstacle.x() * scaleX(area));
      var width = (int) Math.ceil(Fly.OBSTACLE_WIDTH * scaleX(area));
      var top = toY(area, obstacle.centerY() + obstacle.length() / 2);
      var height = (int) (obstacle.length() * scaleY(area));
      graphics.fillRect(x, top, width, height);
    }
  }

  /**
   * Dessine le joueur sous la forme d'un triangle pointant vers la droite, tourné
   * autour de son centre vers le haut ou vers le bas selon sa vitesse verticale.
   * Le repère d'origine est rétabli à la fin.
   *
   * @param graphics contexte graphique à utiliser
   * @param area     zone disponible pour le dessin
   */
  private void drawPlayer(Graphics2D graphics, Rectangle area) {
    var centerX = area.x + (int) (Fly.PLAYER_X * scaleX(area));
    var centerY = toY(area, fly.altitude());
    var radius = (int) (Fly.PLAYER_RADIUS * Math.min(scaleX(area), scaleY(area)));
    var triangle = new Polygon(new int[] { centerX + radius, centerX - radius, centerX - radius },
        new int[] { centerY, centerY - radius, centerY + radius }, 3);

    var oldTransform = graphics.getTransform();
    graphics.rotate(-Math.atan(fly.verticalSpeed() / Fly.MAX_VERTICAL_SPEED), centerX, centerY);
    graphics.setColor(PLAYER_COLOR);
    graphics.fillPolygon(triangle);
    graphics.setTransform(oldTransform);
  }

  /**
   * Convertit une altitude du modèle (zéro en bas) en ordonnée d'écran.
   *
   * @param area     zone disponible pour le dessin
   * @param altitude altitude dans les coordonnées du modèle
   * @return ordonnée correspondante en pixels
   */
  private static int toY(Rectangle area, double altitude) {
    return area.y + (int) ((Fly.HEIGHT - altitude) * scaleY(area));
  }

  /**
   * Retourne le nombre de pixels par unité horizontale du modèle.
   *
   * @param area zone disponible pour le dessin
   * @return échelle horizontale
   */
  private static double scaleX(Rectangle area) {
    return area.width / Fly.WIDTH;
  }

  /**
   * Retourne le nombre de pixels par unité verticale du modèle.
   *
   * @param area zone disponible pour le dessin
   * @return échelle verticale
   */
  private static double scaleY(Rectangle area) {
    return area.height / Fly.HEIGHT;
  }
}