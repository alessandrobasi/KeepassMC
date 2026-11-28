package it.alessandrobasi.keepassmc.client.command;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a {@link KeepassmcFabricCommand} to be auto-registered under /keepassmc by {@link KeepassmcCommand}. */
@Retention(RetentionPolicy.RUNTIME) // without this, reflection can't see the annotation
@Target(ElementType.TYPE)
public @interface FabricAnnotationCommand {

    String name();

    /** Arguments shown in /keepassmc help after the name, e.g. "[single|double]". */
    String usage() default "";

    /** Lang key (assets/keepassmc/lang) of the line shown in /keepassmc help. */
    String description() default "";
}
