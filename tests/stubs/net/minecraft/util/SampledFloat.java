package net.minecraft.util;

/** Doble de compilación: en 1.20.1 volumen y tono son valores muestreados. */
public interface SampledFloat {
    float sample(float partialTick);

    /** Valor fijo, que es lo que usa SIEGE. */
    final class Constant implements SampledFloat {
        private final float value;

        public Constant(float value) {
            this.value = value;
        }

        @Override
        public float sample(float partialTick) {
            return value;
        }
    }
}
