package multitask.controller;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
	/** Indique si on a perdu */
	private boolean running;
	/** Indique que l'on veut couper la boucle de jeu */
	private boolean quit;
	/** Indique si on est dans le menu principale ou en jeu */
	private boolean launched;
	/**
	 * Listes des differentes listes de boutons:<br>
	 * 0 : TitleScreenButtons<br>
	 * 1 : InGameButtons<br>
	 * 2 : PauseButtons
	 */
	private final List<List<Button>> buttonsLists;
	/***
	 * Numéro de la liste de boutons utilisé actuellement.<br>
	 * 0 : TitleScreenButtons<br>
	 * 1 : InGameButtons<br>
	 * 2 : PauseButtons
	 */
	private int currentButtons;
	/** Largeur de la fenetre **/
	private final int width;
	/** Hauteur de la fenetre **/
	private final int height;
	
	private void togglePause() {
		model.togglePause();
		changeButtonsList(model.isPaused() ? 2 : 1);
	}

	/**
	 * Crée un contrôleur associé au modèle, à la vue et au contexte graphique
	 * fournis.
	 *
	 * @param context contexte dans lequel les événements clavier sont récupérés
	 */
	public Controller(ApplicationContext context) {
		Objects.requireNonNull(context);
		this.context = context;
		this.buttonsLists = new ArrayList<>();
		currentButtons = 0;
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
	public void run() {
		initButtonsLists();
		restartGame();
		var lastTime = System.nanoTime();
		while (true) {
			var now = System.nanoTime();
			var dt = Math.min((now - lastTime) / 1_000_000_000.0, MAX_DT);
			lastTime = now;
			pollInput();
			if (launched && input.isKeyJustPressed(Key.ESCAPE)) {
				togglePause();
				if (model.isPaused()) {
					changeButtonsList(2); // PausedButtons
				} else {
					changeButtonsList(1); // InGameButtons
				}
			}
			if (quit) { // || (input.isKeyJustPressed(Key.ESCAPE) && running == false)
				return;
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
	 * Initialise les listes de boutons: <br>
	 * 0 : TitleScreenButtons<br>
	 * 1 : InGameButtons<br>
	 * 2 : PauseButtons
	 */
	private void initButtonsLists() {
		List<Button> TitleScreenButtons = new ArrayList<>();
		List<Button> InGameButtons = new ArrayList<>();
		List<Button> PauseButtons = new ArrayList<>();
		TitleScreenButtons
				.add(new Button("Jouer", Color.GREEN, Outils.CenterRect(width / 2, height / 2 - 200, 400, 300), _ -> {
					launched = true;
					model.launch();
					changeButtonsList(1);
				}));
		TitleScreenButtons.add(
				new Button("Quitter", Color.RED, Outils.CenterRect(width / 2, height / 2 + 200, 400, 300), _ -> quit = true));
		InGameButtons.add(new Button("QUIT", Color.GRAY, Outils.CenterRect(25, 25, 40, 40), _ -> quit = true));
		PauseButtons.add(new Button("Reprendre", Color.GREEN, Outils.CenterRect(width / 2, height / 2 - 200, 400, 300),
				_ -> togglePause()));
		PauseButtons.add(
				new Button("Quitter", Color.RED, Outils.CenterRect(width / 2, height / 2 + 200, 400, 300), _ -> quit = true));
		buttonsLists.add(TitleScreenButtons);
		buttonsLists.add(InGameButtons);
		buttonsLists.add(PauseButtons);
	}

	/**
	 * Vide la file des événements disponibles et transmet les événements clavier à
	 * leur traitement. Les événements d'autres types sont consommés sans action
	 * particulière.
	 */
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

	/**
	 * Bascule la liste de boutons utilisé vers la liste index
	 * 
	 * @param index index de la liste vers laquel on bascule: <br>
	 *              0 : TitleScreenButtons<br>
	 *              1 : InGameButtons<br>
	 *              2 : PauseButtons
	 */
	private void changeButtonsList(int index) {
		if (index >= 0 && index < buttonsLists.size()) {
			currentButtons = index;
			model.replaceButtons(buttonsLists.get(index));
		}
	}
	
	/**
	 * Verifie si un bouton de la liste de bouton utilisé actuellement est appuyé
	 */
	private void checkButtonPressed() {
		if (input.isPointerJustPressed()) {
			var location = input.PointerLocation();
			int x = location.x();
			int y = location.y();
			for (var button : buttonsLists.get(currentButtons)) {
				if (button.rect().contains(x, y)) {
					button.fonction().accept(null);
				}
			}
		}
	}
	
	/**
	 * Relance le jeu de zéro en créant un nouveau model et viewers et en réinitialisant 
	 * les variables pour arriver sur le menu principal
	 */
	
	private void restartGame() {
		this.model = new Model(null);
		var viewers = new Viewers();
		addGame(model, viewers, new Balance(), 0, BalanceView::new);
		addGame(model, viewers, new Avoid(), 5, AvoidView::new);
		addGame(model, viewers, new Circle(), 10, CircleView::new);
		addGame(model, viewers, new Touch(), 15, TouchView::new);
		addGame(model, viewers, new Fly(), 20, FlyView::new);

		this.view = new GeneralView(context, viewers);

		launched = false;
		running = true;
		quit = false;

		changeButtonsList(0); // TitleScreenButtons

	}
	
	/**
	 * Ajoute un game à un model et sa view a un viewvers
	 * 
	 * @param model model auquel sera ajouté le game
	 * @param viewers viewers auquel sera ajouté la view du game
	 * @param game qui sera ajouté au model
	 * @param time nombre de secondre apres lequel le jeu sera activé
	 * @param factory fonction d'initialisation de la view du jeu associé
	 */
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

	/**
	 * Convertit un événement Pointeur en mise à jour de l'état du Pointeur.
	 *
	 * @param event événement Pointeur à interpréter
	 */
	private void handlePointer(PointerEvent event) {
		switch (event.action()) {
		case POINTER_DOWN -> {
			input.pointerDown();
			input.updateLocation(event.location());
		}
		case POINTER_UP -> {
			input.pointerUp();
			input.updateLocation(event.location());
		}
		case POINTER_MOVE -> input.updateLocation(event.location());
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
			}
		}
	}
}
