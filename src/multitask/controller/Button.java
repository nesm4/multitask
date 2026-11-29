package multitask.controller;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Bouton cliquable pour les menus.
 *	
 * @param title texte à afficher sur le bouton
 * @param title color du bouton à afficher
 * @param rect rectangle de collision et d'affichage du bouton
 * @param fonction fonction exécutée quand le bouton est cliqué
 */

public record Button(String title, Color color, Rectangle rect, Consumer<Void> fonction) {
	public Button {
		Objects.requireNonNull(title);
		Objects.requireNonNull(color);
		Objects.requireNonNull(rect);
		Objects.requireNonNull(fonction);
	}
}
