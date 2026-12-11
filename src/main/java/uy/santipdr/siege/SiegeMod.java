package uy.santipdr.siege;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import uy.santipdr.siege.client.SiegeConfig;
import uy.santipdr.siege.client.SiegeClientWiring;

@Mod(SiegeMod.MOD_ID)
public final class SiegeMod {
    public static final String MOD_ID = "siege";
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID);

    // Existing approved soundtrack.
    public static final RegistryObject<SoundEvent> TALE_CRUEL_WORLD = sound("music.tale_cruel_world");
    public static final RegistryObject<SoundEvent> DARKEST_OF_DAYS = sound("music.darkest_of_days");
    public static final RegistryObject<SoundEvent> KAPTAIN_MUSIC_BOX = sound("music.kaptain_music_box");
    public static final RegistryObject<SoundEvent> HEAVENS_GIFT = sound("music.heavens_hell_sent_gift");
    public static final RegistryObject<SoundEvent> ARC_ENEMY = sound("music.arc_enemy");

    // SIEGE 5.60: these are the only two new music choices approved by the player.
    // The events are harmless when their source masters are not bundled; SiegeMusic
    // exposes them only when the prepared OGG actually exists in the JAR.
    public static final RegistryObject<SoundEvent> A_STRANGER_I_REMAIN = sound("music.a_stranger_i_remain");
    public static final RegistryObject<SoundEvent> RECEIVE_YOU_HYPERACTIVE = sound("music.receive_you_the_hyperactive");

    public static final RegistryObject<SoundEvent> UI_HOVER = sound("ui.hover");
    public static final RegistryObject<SoundEvent> UI_CLICK = sound("ui.click");
    public static final RegistryObject<SoundEvent> UI_BACK = sound("ui.back");
    public static final RegistryObject<SoundEvent> UI_TRACK = sound("ui.track");

    public SiegeMod() {
        SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        SiegeConfig.load();
        // CopyPasteMod: el atajo abre la ficha sin que el lector de teclas tenga
        // que conocer las pantallas. El cableado vive del lado del cliente.
        SiegeClientWiring.install();
    }

    private static RegistryObject<SoundEvent> sound(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD_ID, id)));
    }
}
