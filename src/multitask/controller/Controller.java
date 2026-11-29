package multitask.controller;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.github.forax.zen.ApplicationContext;
import com.github.forax.zen.KeyboardEvent;
import com.github.forax.zen.KeyboardEvent.Action;
import com.github.forax.zen.KeyboardEvent.Key;
import com.github.forax.zen.PointerEvent;

import multitask.model.Game;
import multitask.model.Model;
import multitask.model.games.Avoid;
import multitask.model.games.Balance;
import multitask.model.games.Circle;
import multitask.model.games.Fly;
import multitask.model.games.Touch;
import multitask.view.GeneralView;
import multitask.view.View;
import multitask.view.Viewers;
import multitask.view.games.AvoidView;
import multitask.view.games.BalanceView;
import multitask.view.games.CircleView;
import multitask.view.games.FlyView;
import multitask.view.games.GameView;
import multitask.view.games.TouchView;

/**
 * Contrôleur principal : collecte les événements clavier, met à jour le modèle
 * et demande le rendu de la vue à chaque itération de la boucle de jeu.
 */
public final class Controller {

  /** Durée cible d'une image, en secondes (environ 60 images par seconde). */
  private static final double TARGET_DT = 1.0 / 60;
  /**
   * Durée maximale d'un pas de simulation, en secondes, pour limiter les grands
   * sauts temporels.
   */
  private static final double MAX_DT = 0.05;

  /** Modèle contenant l'état des mini-jeux. */
  private Model model;
  /** Vue chargée d'afficher l'état courant du modèle. */
  private View view;
  /** État des touches maintenues et nouvellement pressées. */
  private final Input input;
  /** Contexte graphique utilisé pour récupérer les événements clavier. */
  private final ApplicationContext context;
  /** Indique si la boucle principale doit continuer. */
  private boolean running;
  private boolean quit;
  private boolean launched;
  
  private List<List<Button>> ButtonsLists; //0 title_screen 1 in game buttons 2 pause buttons
  private int CurrentButtons;
  private int width;
	private int height;
	
  /**
   * Crée un contrôleur associé au modèle, à la vue et au contexte graphique
   * fournis.
   *
   * @param model   modèle à faire évoluer
   * @param view    vue à redessiner à chaque image
   * @param context contexte dans lequel les événements clavier sont récupérés
   */
  public Controller(ApplicationContext context) {
    this.context = context;
    this.ButtonsLists = new ArrayList<>();
    CurrentButtons = 0;
    input = new Input();
    running = true;
    launched = true;
    quit = false;
    var screen = context.getScreenInfo();
    width = screen.width();
    height = screen.height();
    
    super();
  }

  /**
   * Exécute la boucle principale jusqu'à ce que le modèle signale la fin de la
   * partie ou que l'attente entre deux images soit interrompue.
   *
   * <p>
   * À chaque itération, cette méthode calcule le temps écoulé depuis l'image
   * précédente, plafonne ce pas à {@link #MAX_DT}, traite les événements, met à
   * jour le modèle, avance l'état temporel de l'entrée, dessine l'image puis
   * attend si nécessaire pour approcher la fréquence cible définie par
   * {@link #TARGET_DT}.
   * </p>
   */
	public boolean run() {
		initButtonsLists();
		restartGame();
		var lastTime = System.nanoTime();
		while (true) {
			var now = System.nanoTime();
			var dt = Math.min((now - lastTime) / 1_000_000_000.0, MAX_DT);
			lastTime = now;
			pollInput();
			if (launched && input.isKeyJustPressed(Key.ESCAPE)) {
				model.togglePause();
				if(model.isPaused()) {
					changeButtonsList(2); //PausedButtons
				}
				else {
					changeButtonsList(1); //InGameButtons
				}
			}
			if (quit) { // || (input.isKeyJustPressed(Key.ESCAPE) && running == false)
				return false;
			}
			checkButtonPressed();
			running = model.update(dt, input);
			view.render(model);
			if (!running && input.isKeyJustPressed(Key.R)) {
				restartGame();
			}
			input.nextFrame();
			sleepUntilNextFrame(now);
		}
	}

  /**
   * Vide la file des événements disponibles et transmet les événements clavier à
   * leur traitement. Les événements d'autres types sont consommés sans action
   * particulière.
   */
	
	private void initButtonsLists() {
		List<Button> TitleScreenButtons = new ArrayList<>();
		List<Button> InGameButtons = new ArrayList<>();
		List<Button> PauseButtons = new ArrayList<>();
		TitleScreenButtons.add(new Button("Jouer", Color.GREEN, Outils.CenterRect(width/2, height/2 - 200, 400, 300), _ -> 
		{
			launched = true;
			model.launch(); 
			changeButtonsList(1);
		}
		, false));
		TitleScreenButtons.add(new Button("Quitter", Color.RED, Outils.CenterRect(width/2, height/2 + 200, 400, 300), _ -> quit = true, false));
		InGameButtons.add(new Button("QUIT", Color.GRAY, Outils.CenterRect(25, 25, 40, 40), _ -> quit = true, false));
		PauseButtons.add(new Button("Reprendre", Color.GREEN, Outils.CenterRect(width / 2, height / 2 - 200, 400, 300),
				_ -> model.togglePause(), true));
		PauseButtons.add(new Button("Quitter", Color.RED, Outils.CenterRect(width / 2, height / 2 + 200, 400, 300),
				_ -> quit = true, true));
		ButtonsLists.add(TitleScreenButtons);
		ButtonsLists.add(InGameButtons);
		ButtonsLists.add(PauseButtons);
	}
	
	private void pollInput() {
    for (var b = true; b;) {
      b = switch (context.pollEvent()) {
      case null -> false;
      case KeyboardEvent ke -> {
        handleKey(ke);
        yield true;
      }
      case PointerEvent p -> {
        handlePointer(p);
        yield true;
      }
      default -> true;
      };
    }
  }
	
	private void changeButtonsList(int index) {
		CurrentButtons = index;
		model.replaceButtons(ButtonsLists.get(index));
	}
	
	private void checkButtonPressed() {
		if (input.isPointerJustPressed()) {
			var location = input.PointerLocation();
			int x = location.x();
			int y = location.y();
			for (var button : ButtonsLists.get(CurrentButtons)) {
				if (button.rect().contains(x, y) && (!button.hidden() || model.isPaused())) {
					button.fonction().accept(null);
				}
			}
		}
	}
	
	private void restartGame() {
		this.model = new Model(null);
		var viewers = new Viewers();
		addGame(model, viewers, new Balance(), 14, BalanceView::new);
		addGame(model, viewers, new Avoid(), 5, AvoidView::new);
		addGame(model, viewers, new Circle(), 10, CircleView::new);
		addGame(model, viewers, new Touch(), 12, TouchView::new);
		addGame(model, viewers, new Fly(), 0, FlyView::new);
		
		this.view = new GeneralView(context, viewers);
		
		launched = false;
		running = true;
    quit = false;
    
    changeButtonsList(0); //TitleScreenButtons
		
	}
	
	private static <G extends Game> void addGame(Model model, Viewers viewers, G game, int time,
      Function<G, GameView> factory) {
    model.addGame(game, time);
    viewers.addGame(game, factory.apply(game));
  }
  /**
   * Convertit un événement clavier en mise à jour de l'état des touches.
   *
   * @param event événement clavier à interpréter
   */
	private void handleKey(KeyboardEvent event) {
    var gameKey = event.key();
    switch (event.action()) {
    case Action.KEY_PRESSED -> input.keyDown(gameKey);
    case Action.KEY_RELEASED -> input.keyUp(gameKey);
    }
  }
  
  private void handlePointer(PointerEvent event) {
    switch (event.action()) {
    case POINTER_DOWN-> {
    	input.pointerDown();
    	input.UpdateLocation(event.location());
    }
    case POINTER_UP -> {
    	input.pointerUp();
    	input.UpdateLocation(event.location());
    }
		case POINTER_MOVE -> input.UpdateLocation(event.location());
    }
    
  }
  
  /**
   * Attend la fin de l'intervalle cible d'une image si le traitement courant
   * s'est terminé assez tôt.
   *
   * @param lastTime instant de référence de l'image courante, mesuré par
   *                 {@link System#nanoTime()}
   */
  private void sleepUntilNextFrame(long lastTime) {
    var elapsedTime = (System.nanoTime() - lastTime) / 1_000_000;
    var sleepTime = (long) (TARGET_DT * 1000) - elapsedTime;
    if (sleepTime > 0) {
      try {
        Thread.sleep(sleepTime);
      } catch (InterruptedException e) {
        running = false;
      }
    }
  }
}
