package net.minecraft.resources;
public final class ResourceLocation {
    private final String namespace, path;
    public ResourceLocation(String value) { this("minecraft", value); }
    public ResourceLocation(String namespace, String path) { this.namespace = namespace; this.path = path; }
    public String getNamespace() { return namespace; }
    public String getPath() { return path; }
    public String toString() { return namespace + ":" + path; }
    @Override public boolean equals(Object other) {
        return other instanceof ResourceLocation r && r.namespace.equals(namespace) && r.path.equals(path);
    }
    @Override public int hashCode() { return toString().hashCode(); }
}
