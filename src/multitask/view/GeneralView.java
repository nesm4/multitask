package multitask.view;

import com.github.forax.zen.ApplicationContext;

import multitask.controller.Button;
import multitask.controller.Outils;
import multitask.model.Model;
import multitask.model.Slot;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Vue générale de la partie : dessine l'arrière-plan, le temps écoulé et une
 * grille contenant les vues de chaque mini-jeu.
 */
public final class GeneralView implements View {

  /** Couleur de fond de la fenêtre. */
  public static final Color BACKGROUND = new Color(245, 238, 223);
  
  public static final Color SCORE_COLOR = Color.BLACK;
  
  public static final Color TEXT_COLOR = Color.GRAY;
  
  /** Hauteur réservée à la zone supérieure de l'interface, en pixels. */
  private static final int HUD_HEIGHT = 20;
  /** Espacement utilisé entre les zones dessinées, en pixels. */
  private static final int PADDING = 10;
  /** Marge autour de la grille et de la zone d'informations, en pixels. */
  private static final int MARGIN = 20;

  /**
   * Contexte graphique qui fournit la taille d'écran et réalise le rendu des
   * images.
   */
  private final ApplicationContext context;
  /** Registre des vues spécialisées des mini-jeux. */
  private final Viewers viewers;
  /** Largeur de l'écran relevée à la construction, en pixels. */
  private final int width;
  /** Hauteur de l'écran relevée à la construction, en pixels. */
  private final int height;
  
  /**
   * Crée la vue et mémorise les dimensions de l'écran courant.
   *
   * @param context contexte graphique utilisé pour le rendu
   * @param viewers registre permettant de retrouver la vue de chaque mini-jeu
   * @throws NullPointerException si {@code context} ou {@code viewers} est
   *                              {@code null}
   */
  public GeneralView(ApplicationContext context, Viewers viewers) {
    this.context = Objects.requireNonNull(context);
    this.viewers = Objects.requireNonNull(viewers);
    var screen = context.getScreenInfo();
    width = screen.width();
    height = screen.height();
    super();
  }

  /**
   * Demande au contexte graphique de dessiner une image représentant l'état
   * actuel du modèle.
   *
   * @param model modèle contenant le temps de partie et les mini-jeux à afficher
   * @throws NullPointerException si {@code model} est {@code null}
   */
  public void render(Model model) {
    Objects.requireNonNull(model);
    context.renderFrame(graphics -> draw(graphics, model));
  }

  /**
   * Dessine le fond, l'affichage du temps puis la grille des mini-jeux. Les
   * cellules sont réparties sur un nombre de colonnes et de lignes visant une
   * grille approximativement carrée.
   *
   * @param graphics surface graphique de l'image en cours
   * @param model    modèle contenant l'état à dessiner
   */
  private void drawGames(Graphics2D graphics, Model model) {
    var slots = model.slots().stream().filter(s -> s.active()).sorted(Comparator.comparing(Slot::activationTime)).toList();
    var n = slots.size();
    if (n > 0) {
      var cols = (int) Math.ceil(Math.sqrt(n));
      var rows = (int) Math.ceil((double) n / cols);
      var areaWidth = width - 2 * MARGIN - PADDING;
      var areaHeight = height - HUD_HEIGHT - 2 * MARGIN - PADDING;
      var lastrow = n / cols;
      var ColsInRow = cols;
      
			for (var i = 0; i < n; i++) {
				var col = i % cols;
				var row = i / cols;
				
				if (row == lastrow) {
					ColsInRow = n % cols;
				}

				var cellWidth = areaWidth / ColsInRow;
				var cellHeight = areaHeight / rows;
				
				var x = PADDING + MARGIN + col * cellWidth;
				var y = HUD_HEIGHT + MARGIN + row * cellHeight;
				var bounds = new Rectangle(x, y, cellWidth - PADDING, cellHeight - PADDING);
				drawSlot(graphics, slots.get(i), model, bounds);
			}
		}
  }
  
  
  private void draw(Graphics2D graphics, Model model) {
  	drawBackground(graphics);
  	if(model.isLaunched()) {
  		drawScore(graphics, model);
	  	drawGames(graphics, model);
	  	if(model.isPaused() || !model.isNoGameFailed()) {
	  		blurScreen(graphics);
	  	}
	  	if(!model.isNoGameFailed()) {
	  		drawLoseScreen(graphics, model);
	  	}
  	}
    drawButtons(graphics, model);
  }
  
  private void drawBackground(Graphics2D graphics) {
  	graphics.setColor(BACKGROUND);
    graphics.fillRect(0, 0, width, height);
  }
  
	private void drawButtons(Graphics2D graphics, Model model) {
		for (var button : model.buttons()) {
			if (model.isPaused() || !button.hidden()) {
				graphics.setColor(button.color());
				graphics.fillRoundRect(button.rect().x, button.rect().y, button.rect().width, button.rect().height, 100, 100);

				graphics.setColor(new Color(0, 0, 0));
				graphics.setStroke(new BasicStroke(3));
				graphics.drawRoundRect(button.rect().x, button.rect().y, button.rect().width, button.rect().height, 100, 100);

				var milieuButtonX = button.rect().x + button.rect().width / 2;
				var milieuButtonY = button.rect().y + button.rect().height / 2;
				Outils.centerText(graphics, button.title(), milieuButtonX, milieuButtonY, 20);
			}
		}
  }
	
	private void drawLoseScreen(Graphics2D graphics, Model model) {
		graphics.setColor(Color.RED);
    centerText(graphics, "Votre temps à été de " + model.time() + " s", new Rectangle(width/2, height/2 - 50, 0, 0), 40);
    centerText(graphics, "Presser R pour rejouer.", new Rectangle(width/2, height/2, 0, 0), 40);
	}

	private void blurScreen(Graphics2D graphics) {
		graphics.setColor(new Color(0, 0, 0, 120));
		graphics.fillRect(0, 0, width, height);
	}
	
	private static void centerText(Graphics2D graphics, String text, Rectangle bounds, int size) {
  	graphics.setFont(new Font("Dialog", Font.PLAIN, size));
    var fm = graphics.getFontMetrics();
    var x = bounds.x + (bounds.width - fm.stringWidth(text)) / 2;
    var y = bounds.y + bounds.height / 2;
    graphics.drawString(text, x, y);
  }
	
  /**
   * Dessine le temps entier écoulé depuis le début de la partie dans la zone
   * supérieure.
   *
   * @param graphics surface graphique de l'image en cours
   * @param model    modèle fournissant le temps écoulé
   */
  private void drawScore(Graphics2D graphics, Model model) {
    graphics.setColor(Color.WHITE);
    graphics.setFont(graphics.getFont().deriveFont(Font.BOLD, 18f));
    String text = String.format("Temps : " + model.time() + " s");
    Outils.centerText(graphics, text, PADDING + MARGIN, 30 + MARGIN, 20);
  }

  /**
   * Dessine la cellule d'un mini-jeu. Un jeu inactif affiche un compte à rebours
   * ; un jeu actif affiche un contour puis délègue son contenu à la vue
   * spécialisée correspondante.
   *
   * @param graphics surface graphique de l'image en cours
   * @param slot     emplacement contenant le mini-jeu et son état d'activation
   * @param model    modèle utilisé pour calculer le compte à rebours
   * @param bounds   rectangle de la cellule à dessiner
   */
  private void drawSlot(Graphics2D graphics, Slot slot, Model model, Rectangle bounds) {
  	
  	
    graphics.setColor(viewers.view(slot.game()).BackgroundColor());
    graphics.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 12, 12);
    
    if (!slot.active()) {
      var remaining = Math.max(0, slot.activationTime() - model.time());
      graphics.setColor(Color.GRAY);
      graphics.setFont(graphics.getFont().deriveFont(Font.PLAIN, 14f));
      var milieuBoundsX = bounds.x + bounds.width/2;
      var milieuBoundsY = bounds.y + bounds.height/2;
      Outils.centerText(graphics, "Dans " + remaining + " s...", milieuBoundsX, milieuBoundsY, 20);
      return;
    }

    graphics.setColor(new Color(90, 200, 120));
    graphics.setStroke(new BasicStroke(3));
    graphics.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 12, 12);

    var inner = new Rectangle(bounds.x + 10, bounds.y + 26, bounds.width - 20, bounds.height - 52);
    viewers.view(slot.game()).render(graphics, inner);
    
    if(model.failedSlots().contains(slot)) {
    	graphics.setStroke(new BasicStroke(10));
    	graphics.setColor(Color.RED);
    	graphics.drawLine(bounds.x + 10, bounds.y + 10, bounds.x + bounds.width - 10, bounds.y + bounds.height - 10);
    	graphics.drawLine(bounds.x + bounds.width - 10, bounds.y + 10, bounds.x + 10, bounds.y + bounds.height - 10);
    }
  }
  
}