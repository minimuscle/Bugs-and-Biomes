package bugsandbiomes.client;

import bugsandbiomes.SpeciesProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** Headless regression check: baking alone cannot detect floating model parts. */
public final class ModelConnections {
    private record Box(String part, Vector3f center, Vector3f[] edges) {
        float radius(Vector3f axis) {
            return Math.abs(edges[0].dot(axis))+Math.abs(edges[1].dot(axis))+Math.abs(edges[2].dot(axis));
        }

        boolean separated(Box other, Vector3f axis) {
            return Math.abs(center.dot(axis)-other.center.dot(axis)) >
                    radius(axis)+other.radius(axis)+.0001f*axis.length();
        }

        // Separating axis test for cuboids transformed by the actual joint poses.
        boolean touches(Box other) {
            for (int i=0;i<3;i++) {
                if (separated(other,edges[i]) || separated(other,other.edges[i])) return false;
            }
            for (var a : edges) for (var b : other.edges) {
                if (separated(other,a.cross(b,new Vector3f()))) return false;
            }
            return true;
        }
    }

    static List<String> detached(ModelPart root) {
        var boxes = new ArrayList<Box>();
        root.visit(new PoseStack(), (pose,path,index,cube) -> {
            var matrix = pose.pose();
            var center = new Vector3f(cube.maxX+cube.minX,cube.maxY+cube.minY,cube.maxZ+cube.minZ)
                    .div(32).mulPosition(matrix).mul(16);
            boxes.add(new Box(path,center,new Vector3f[]{
                    new Vector3f((cube.maxX-cube.minX)/2,0,0).mulDirection(matrix),
                    new Vector3f(0,(cube.maxY-cube.minY)/2,0).mulDirection(matrix),
                    new Vector3f(0,0,(cube.maxZ-cube.minZ)/2).mulDirection(matrix)}));
        });
        if (root.hasChild("flight1") && !root.getChild("flight1").visible)
            boxes.removeIf(box -> box.part.startsWith("/flight"));
        var vertical = new Vector3f(0,1,0);
        float bottom = Float.NEGATIVE_INFINITY;
        for (var box : boxes) bottom = Math.max(bottom,box.center.y + box.radius(vertical));
        if (bottom>24.22f || bottom<23.65f) return List.of("ground at "+bottom);
        var connected = new ArrayList<Box>();
        connected.add(boxes.stream().filter(box -> box.part.equals("/body")).findFirst().orElseThrow());
        boxes.remove(connected.getFirst());
        for (int i=0;i<connected.size();i++) {
            var base = connected.get(i);
            for (int j=boxes.size()-1;j>=0;j--)
                if (base.touches(boxes.get(j))) connected.add(boxes.remove(j));
        }
        return boxes.stream().map(box->box.part+" "+box.center).toList();
    }

    public static void main(String[] args) {
        int errors=0, models=0;
        for (var species : SpeciesProfile.ALL.values()) {
            if (species.original()) continue;
            var root = WildModel.geometry(species).bakeRoot();
            var model = new WildModel<>(root);
            int pairs = switch (species.group()) {
                case "Spiders", "Scorpions" -> 4;
                case "Mantises" -> 2; // folded forelegs use the arm joints
                case "Myriapods" -> -1;
                default -> switch (species.id()) {
                    case "garden_snail" -> 0;
                    case "common_woodlouse" -> 7;
                    case "giant_vinegaroon" -> 4;
                    default -> 3;
                };
            };
            for (int side : new int[]{-1,1}) {
                int count=0;
                while (root.hasChild("leg"+side+"_"+count)) count++;
                if (pairs<0 ? count<7 : count!=pairs) throw new AssertionError(species.id()+" leg count "+count);
                if (species.flies() && !root.hasChild("wing"+side)) throw new AssertionError(species.id()+" wings");
            }
            models++;
            for (int step=-16;step<=16;step++) {
                float phase = step/16f;
                model.pose((float)Math.sin(phase*8),phase*3.14159f,step==0?0:1,phase,Math.abs(phase));
                var result=detached(root);
                if (!result.isEmpty()) {
                    errors++;
                    System.out.println(species.id()+" "+step+" "+result.size()+" "+result.getFirst());
                    break;
                }
            }
        }
        System.out.println(models+" models, "+errors+" disconnected");
        if (errors>0) throw new AssertionError("Detached model parts");
    }
}
