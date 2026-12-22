import java.nio.file.*;
import java.util.List;
import net.fabricmc.tinyremapper.*;
import net.fabricmc.tinyremapper.extension.mixin.MixinExtension;

/** Remap mappings von nach in.jar out.jar klassenpfad */
public class Remap {
   public static void main(String[] a) throws Exception {
      TinyRemapper r = TinyRemapper.newRemapper().withMappings(TinyUtils.createTinyMappingProvider(Path.of(a[0]), a[1], a[2])).extension(new MixinExtension()).build();
      Files.deleteIfExists(Path.of(a[4]));
      try (OutputConsumerPath o = new OutputConsumerPath.Builder(Path.of(a[4])).build()) {
         o.addNonClassFiles(Path.of(a[3]));
         for (String p : a[5].split(":")) r.readClassPath(Path.of(p));
         r.readInputs(Path.of(a[3]));
         r.apply(o);
      } finally { r.finish(); }
   }
}
