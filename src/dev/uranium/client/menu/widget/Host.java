package dev.uranium.client.menu.widget;

/** What a widget can ask of the screen it is on. */
public interface Host {
	void play(Sound sound);

	/** A widget has changed its setting: it flashes, every value is read again and the narrator says the new one. */
	void changed(Widget widget, Sound sound);

	void burst(double x, double y, int sparks);

	/** Shows a sentence at the bottom until the focus moves. */
	void notice(String text);

	void clearNotice();

	/** Something did not work. The sentence says why. */
	void refuse(String why);

	/** The next key belongs to this widget. */
	void listen(KeyBind key);

	/** What is typed from now on goes into this field. */
	void edit(TextField field);
}
