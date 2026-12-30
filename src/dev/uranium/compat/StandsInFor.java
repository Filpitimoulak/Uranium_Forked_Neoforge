package dev.uranium.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * On a mixin: methods of the game that Uranium's own code does the work of, besides those the mixin hooks into. When another mod
 * changes one of them, the change would be lost, so the module stays off. Written as {@code full.name.of.Class.method}, or
 * with a {@code *} instead of the method for all of them.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface StandsInFor {
	String[] value() default {};

	/** Methods that still run from start to end, but with their work already done. Only changes in the middle of them are lost. */
	String[] middleOf() default {};
}
