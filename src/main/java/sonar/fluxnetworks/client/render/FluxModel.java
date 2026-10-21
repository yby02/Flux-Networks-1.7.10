package sonar.fluxnetworks.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import sonar.fluxnetworks.FluxNetworks;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Renders the 1.12.2 block model JSONs (assets/fluxnetworks/models/block) with the 1.7.10 Tessellator,
 * so the devices keep their original shapes. Supports what those models use: cuboid elements with per-face
 * textures / uv / tintindex, element rotation, and whole-model x/y rotations in 90 degree steps (blockstate
 * submodels).
 */
@SideOnly(Side.CLIENT)
public class FluxModel {

    /** face order matches ForgeDirection: down, up, north, south, west, east */
    private static final String[] FACE_NAMES = {"down", "up", "north", "south", "west", "east"};

    public final List<Element> elements = new ArrayList<>();
    /** texture variables declared by the model itself ("0" -> "fluxnetworks:model/gray") */
    public final Map<String, String> textures = new HashMap<>();

    public static class Face {
        String texture;
        float[] uv;
        int tintIndex = -1;
    }

    public static class Element {
        float[] from;
        float[] to;
        final Face[] faces = new Face[6];
        float[] rotOrigin;
        char rotAxis;
        float rotAngle;
    }

    /**
     * Supplies the colour for a face's tintindex (RGB, -1 = no tint).
     */
    public interface TintProvider {
        int getColor(int tintIndex);
    }

    public static FluxModel load(IResourceManager manager, String name) {
        FluxModel model = new FluxModel();
        ResourceLocation location = new ResourceLocation(FluxNetworks.MODID, "models/block/" + name + ".json");
        try (InputStream in = manager.getResource(location).getInputStream()) {
            JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("textures")) {
                for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("textures").entrySet()) {
                    model.textures.put(e.getKey(), e.getValue().getAsString());
                }
            }
            for (JsonElement el : root.getAsJsonArray("elements")) {
                model.elements.add(parseElement(el.getAsJsonObject()));
            }
        } catch (Exception e) {
            FluxNetworks.logger.error("Failed to load block model {}", location, e);
        }
        return model;
    }

    private static Element parseElement(JsonObject json) {
        Element element = new Element();
        element.from = floats(json.getAsJsonArray("from"));
        element.to = floats(json.getAsJsonArray("to"));
        if (json.has("rotation")) {
            JsonObject rot = json.getAsJsonObject("rotation");
            element.rotOrigin = floats(rot.getAsJsonArray("origin"));
            element.rotAxis = rot.get("axis").getAsString().charAt(0);
            element.rotAngle = rot.get("angle").getAsFloat();
        }
        JsonObject faces = json.getAsJsonObject("faces");
        for (int i = 0; i < 6; i++) {
            if (faces.has(FACE_NAMES[i])) {
                JsonObject f = faces.getAsJsonObject(FACE_NAMES[i]);
                Face face = new Face();
                face.texture = f.get("texture").getAsString();
                if (face.texture.startsWith("#")) {
                    face.texture = face.texture.substring(1);
                }
                face.uv = f.has("uv") ? floats(f.getAsJsonArray("uv")) : defaultUV(element, i);
                if (f.has("tintindex")) {
                    face.tintIndex = f.get("tintindex").getAsInt();
                }
                element.faces[i] = face;
            }
        }
        return element;
    }

    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }

    /** uv taken from the element bounds when a face has none (same rule as 1.12.2) */
    private static float[] defaultUV(Element e, int face) {
        float[] f = e.from, t = e.to;
        switch (face) {
            case 0: return new float[]{f[0], 16 - t[2], t[0], 16 - f[2]};
            case 1: return new float[]{f[0], f[2], t[0], t[2]};
            case 2: return new float[]{16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]};
            case 3: return new float[]{f[0], 16 - t[1], t[0], 16 - f[1]};
            case 4: return new float[]{f[2], 16 - t[1], t[2], 16 - f[1]};
            default: return new float[]{16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]};
        }
    }

    /**
     * All texture names this model can use, given extra texture variables (blockstate level overrides).
     */
    public void collectTextures(Map<String, String> overrides, Set<String> out) {
        for (Element element : elements) {
            for (Face face : element.faces) {
                if (face != null) {
                    String name = resolve(face.texture, overrides);
                    if (name != null) {
                        out.add(name);
                    }
                }
            }
        }
    }

    private String resolve(String variable, Map<String, String> overrides) {
        String name = overrides.get(variable);
        if (name == null) {
            name = textures.get(variable);
        }
        // 1.12.2 lower-cases resource paths ("model/lightBlue"); 1.7.10 jar lookups are case sensitive
        return name == null ? null : name.toLowerCase(Locale.ROOT);
    }

    /**
     * Emits the quads of this model into the tessellator (which must already be drawing quads).
     *
     * @param icons     registered icons by texture name
     * @param overrides texture variables that replace the model's own
     * @param xRot      model rotation around X in degrees (multiple of 90), applied before yRot
     * @param yRot      model rotation around Y in degrees (multiple of 90)
     * @param tint      colour for tinted faces
     * @param shade     true in the world (bake the directional shading into the colour); false for items,
     *                  which are lit through normals
     */
    public void render(Tessellator t, double x, double y, double z, Map<String, IIcon> icons, Map<String, String> overrides,
                       int xRot, int yRot, TintProvider tint, boolean shade) {
        double[][] corners = new double[4][3];
        for (Element element : elements) {
            for (int faceIndex = 0; faceIndex < 6; faceIndex++) {
                Face face = element.faces[faceIndex];
                if (face == null) {
                    continue;
                }
                String name = resolve(face.texture, overrides);
                IIcon icon = name == null ? null : icons.get(name);
                if (icon == null) {
                    continue;
                }
                faceCorners(element, faceIndex, corners);
                for (double[] c : corners) {
                    rotateElement(element, c);
                    rotateModel(c, xRot, yRot);
                }
                double[] normal = normal(corners);
                int color = face.tintIndex >= 0 ? tint.getColor(face.tintIndex) : -1;
                float r = 1, g = 1, b = 1;
                if (color != -1) {
                    r = (color >> 16 & 255) / 255f;
                    g = (color >> 8 & 255) / 255f;
                    b = (color & 255) / 255f;
                }
                if (shade) {
                    float s = diffuse(normal);
                    t.setColorOpaque_F(r * s, g * s, b * s);
                } else {
                    t.setColorOpaque_F(r, g, b);
                    t.setNormal((float) normal[0], (float) normal[1], (float) normal[2]);
                }
                float[] uv = face.uv;
                double u1 = icon.getInterpolatedU(uv[0]), v1 = icon.getInterpolatedV(uv[1]);
                double u2 = icon.getInterpolatedU(uv[2]), v2 = icon.getInterpolatedV(uv[3]);
                // vertex order: top-left, bottom-left, bottom-right, top-right as seen from outside
                t.addVertexWithUV(x + corners[0][0], y + corners[0][1], z + corners[0][2], u1, v1);
                t.addVertexWithUV(x + corners[1][0], y + corners[1][1], z + corners[1][2], u1, v2);
                t.addVertexWithUV(x + corners[2][0], y + corners[2][1], z + corners[2][2], u2, v2);
                t.addVertexWithUV(x + corners[3][0], y + corners[3][1], z + corners[3][2], u2, v1);
            }
        }
    }

    /** the four corners of a face in block units (0..1), counter-clockwise from outside starting top-left */
    private static void faceCorners(Element e, int face, double[][] out) {
        double x0 = e.from[0] / 16, y0 = e.from[1] / 16, z0 = e.from[2] / 16;
        double x1 = e.to[0] / 16, y1 = e.to[1] / 16, z1 = e.to[2] / 16;
        switch (face) {
            case 0: // down
                set(out[0], x0, y0, z1); set(out[1], x0, y0, z0); set(out[2], x1, y0, z0); set(out[3], x1, y0, z1);
                break;
            case 1: // up
                set(out[0], x0, y1, z0); set(out[1], x0, y1, z1); set(out[2], x1, y1, z1); set(out[3], x1, y1, z0);
                break;
            case 2: // north
                set(out[0], x1, y1, z0); set(out[1], x1, y0, z0); set(out[2], x0, y0, z0); set(out[3], x0, y1, z0);
                break;
            case 3: // south
                set(out[0], x0, y1, z1); set(out[1], x0, y0, z1); set(out[2], x1, y0, z1); set(out[3], x1, y1, z1);
                break;
            case 4: // west
                set(out[0], x0, y1, z0); set(out[1], x0, y0, z0); set(out[2], x0, y0, z1); set(out[3], x0, y1, z1);
                break;
            default: // east
                set(out[0], x1, y1, z1); set(out[1], x1, y0, z1); set(out[2], x1, y0, z0); set(out[3], x1, y1, z0);
                break;
        }
    }

    private static void set(double[] v, double x, double y, double z) {
        v[0] = x;
        v[1] = y;
        v[2] = z;
    }

    private static void rotateElement(Element e, double[] v) {
        if (e.rotOrigin == null || e.rotAngle == 0) {
            return;
        }
        double ox = e.rotOrigin[0] / 16, oy = e.rotOrigin[1] / 16, oz = e.rotOrigin[2] / 16;
        double a = Math.toRadians(e.rotAngle);
        double cos = Math.cos(a), sin = Math.sin(a);
        double x = v[0] - ox, y = v[1] - oy, z = v[2] - oz;
        switch (e.rotAxis) {
            case 'x':
                v[1] = oy + y * cos - z * sin;
                v[2] = oz + y * sin + z * cos;
                break;
            case 'y':
                v[0] = ox + x * cos + z * sin;
                v[2] = oz - x * sin + z * cos;
                break;
            default:
                v[0] = ox + x * cos - y * sin;
                v[1] = oy + x * sin + y * cos;
                break;
        }
    }

    /**
     * Blockstate rotation: x first, then y, around the block centre. With these signs "x": 90 turns a
     * downward model to face south and "y": 90 then turns south to west, as in 1.12.2.
     */
    private static void rotateModel(double[] v, int xRot, int yRot) {
        if (xRot != 0) {
            double a = Math.toRadians(-xRot);
            double cos = Math.cos(a), sin = Math.sin(a);
            double y = v[1] - 0.5, z = v[2] - 0.5;
            v[1] = 0.5 + y * cos - z * sin;
            v[2] = 0.5 + y * sin + z * cos;
        }
        if (yRot != 0) {
            double a = Math.toRadians(-yRot);
            double cos = Math.cos(a), sin = Math.sin(a);
            double x = v[0] - 0.5, z = v[2] - 0.5;
            v[0] = 0.5 + x * cos + z * sin;
            v[2] = 0.5 - x * sin + z * cos;
        }
    }

    private static double[] normal(double[][] c) {
        double ax = c[1][0] - c[0][0], ay = c[1][1] - c[0][1], az = c[1][2] - c[0][2];
        double bx = c[2][0] - c[1][0], by = c[2][1] - c[1][1], bz = c[2][2] - c[1][2];
        double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-9) {
            return new double[]{0, 1, 0};
        }
        return new double[]{nx / len, ny / len, nz / len};
    }

    /** vanilla-like directional shading: up 1.0, down 0.5, north/south 0.8, east/west 0.6 */
    private static float diffuse(double[] n) {
        double y = n[1] > 0 ? n[1] * n[1] : n[1] * n[1] * 0.5;
        return (float) Math.min(n[0] * n[0] * 0.6 + y + n[2] * n[2] * 0.8, 1.0);
    }
}
