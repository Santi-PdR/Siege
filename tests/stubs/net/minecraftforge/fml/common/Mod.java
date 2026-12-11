package net.minecraftforge.fml.common;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
/** Compile-time stand-in for Forge's @Mod. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Mod {
    String value();
    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.TYPE, ElementType.FIELD, ElementType.METHOD})
    @interface EventBusSubscriber {
        String modid();
        net.minecraftforge.api.distmarker.Dist[] value() default {};
        Bus bus() default Bus.FORGE;
    }
    enum Bus { FORGE, MOD }
}
