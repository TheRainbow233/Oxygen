package org.oxygen.annotations;

import org.oxygen.module.Category;
import org.lwjgl.input.Keyboard;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

@Retention(RetentionPolicy.RUNTIME)
public @interface ModuleInfo {
    String name();
    Category category();
    boolean toggle() default false;
    boolean noSetEnable() default false;
    int keyCode() default Keyboard.KEY_NONE;
}
