package net.minecraft.client.resources;
import java.util.Locale;
/** Language double driven by -Dsiege.test.language (defaults to Spanish). */
public class LanguageManager {
    private String value = "es_uy";
    public String getSelected() { return value; }
    public void setSelected(String next) { value = next; }
}
