package dev.itzgamesgd.moreminecrafts.client.mob;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Builds a vanilla {@link LayerDefinition} from the box-UV JSON produced by tools/mob-models/build_*.py.
 * Every cube becomes its own child part (c0, c1, ...) so per-cube pivots and rotations are preserved.
 */
final class BbEntityModel {
    private BbEntityModel() {}

    static LayerDefinition load(String resourcePath) {
        try (InputStream in = BbEntityModel.class.getResourceAsStream(resourcePath)) {
            if (in == null) throw new IllegalStateException("Missing model resource " + resourcePath);
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            MeshDefinition mesh = new MeshDefinition();
            addPart(mesh.getRoot(), json.getAsJsonObject("root"));
            return LayerDefinition.create(mesh, json.get("texture_width").getAsInt(), json.get("texture_height").getAsInt());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read model resource " + resourcePath, e);
        }
    }

    private static void addPart(PartDefinition parent, JsonObject part) {
        float[] o = floats(part.getAsJsonArray("offset"));
        PartDefinition def = parent.addOrReplaceChild(part.get("name").getAsString(), CubeListBuilder.create(),
                PartPose.offset(o[0], o[1], o[2]));
        int index = 0;
        for (JsonElement element : part.getAsJsonArray("cubes")) {
            JsonObject cube = element.getAsJsonObject();
            int[] uv = {cube.getAsJsonArray("uv").get(0).getAsInt(), cube.getAsJsonArray("uv").get(1).getAsInt()};
            float[] pivot = floats(cube.getAsJsonArray("pivot"));
            float[] rot = floats(cube.getAsJsonArray("rot"));
            float[] box = floats(cube.getAsJsonArray("box"));
            def.addOrReplaceChild("c" + index++,
                    CubeListBuilder.create().texOffs(uv[0], uv[1]).addBox(box[0], box[1], box[2], box[3], box[4], box[5]),
                    PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2], rot[0], rot[1], rot[2]));
        }
        for (JsonElement child : part.getAsJsonArray("children")) addPart(def, child.getAsJsonObject());
    }

    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) out[i] = array.get(i).getAsFloat();
        return out;
    }
}
