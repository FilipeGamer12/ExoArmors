package dev.exoarmors.compat;

import dev.exoarmors.ExoArmors;
import java.lang.reflect.Method;

/** Iris e Oculus: cada pacote de shaders inclina a orbita do sol do seu jeito. A API publica deles diz quanto; sem eles, tudo fica como no jogo. */
public final class ShaderSun {
    private static Object api; private static Method on, tilt, shade;
    static {
        for (String n : new String[]{"net.irisshaders.iris.api.v0.IrisApi", "net.coderbot.iris.api.v0.IrisApi"}) if (api == null) try {
            Class<?> c = Class.forName(n); on = c.getMethod("isShaderPackInUse"); tilt = c.getMethod("getSunPathRotation"); shade = c.getMethod("isRenderingShadowPass"); api = c.getMethod("getInstance").invoke(null);
        } catch (ClassNotFoundException e) { /* nao instalado */ } catch (ReflectiveOperationException | LinkageError e) { api = null; ExoArmors.LOG.warn("Nao foi possivel ler o sol dos shaders", e); }
    }
    /** O Iris esta instalado, com ou sem um pacote ligado: ele ja muda a ordem em que o jogo desenha. */
    public static boolean present() { return api != null; }
    /** Ha um pacote de shaders desenhando o mundo. */
    public static boolean active() { try { return api != null && (boolean) on.invoke(api); } catch (ReflectiveOperationException e) { return false; } }
    /** Este desenho e o da sombra, visto do sol? */
    public static boolean shadow() { try { return api != null && (boolean) shade.invoke(api); } catch (ReflectiveOperationException e) { return false; } }
    /** Inclinacao da orbita do sol em graus; 0 no jogo puro. */
    public static float tilt() { try { return active() ? (float) tilt.invoke(api) : 0; } catch (ReflectiveOperationException e) { return 0; } }
    private ShaderSun() {}
}
