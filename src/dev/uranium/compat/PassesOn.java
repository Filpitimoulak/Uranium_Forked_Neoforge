package dev.uranium.compat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * On a wrap of ours that doesn't always call the original at once, but where nothing of another mod at the same place is lost. Without it such a wrap counts as
 * standing in for what it wraps, and the part goes off if another mod wraps the same (MixinReader). The value says why.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
public @interface PassesOn {
   String value();
}
