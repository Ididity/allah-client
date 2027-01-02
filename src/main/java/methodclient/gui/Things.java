package methodclient.gui;

import methodclient.core.Lang;
import methodclient.core.Setting;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;

final class Things {
   private static final Map<String, String> NAMES = new HashMap<>();
   private static final Map<String, ItemStack> ICONS = new HashMap<>();
   private static String language = "";

   private Things() {
   }

   static String name(Setting.Kind k, String id) {
      String l = Minecraft.getInstance().getLanguageManager().getSelected();
      if (!l.equals(language)) {
         language = l;
         NAMES.clear();
      }

      return NAMES.computeIfAbsent(k + id, x -> {
         Identifier i = Identifier.tryParse(id);
         if (i == null) {
            return id;
         }

         String n = switch (k) {
            case BLOCK -> BuiltInRegistries.BLOCK.containsKey(i) ? BuiltInRegistries.BLOCK.getValue(i).getName().getString() : null;
            case ITEM -> BuiltInRegistries.ITEM.containsKey(i) ? BuiltInRegistries.ITEM.getValue(i).getDefaultInstance().getHoverName().getString() : null;
            default -> BuiltInRegistries.ENTITY_TYPE.containsKey(i) ? BuiltInRegistries.ENTITY_TYPE.getValue(i).getDescription().getString() : null;
         };
         return n == null ? Lang.f("%s (unbekannt)", i.getPath()) : n;
      });
   }

   static ItemStack icon(Setting.Kind k, String id) {
      return ICONS.computeIfAbsent(k + id, x -> {
         Identifier i = Identifier.tryParse(id);
         if (i == null) {
            return ItemStack.EMPTY;
         }

         Item it = switch (k) {
            case BLOCK -> BuiltInRegistries.BLOCK.containsKey(i) ? block(BuiltInRegistries.BLOCK.getValue(i), i) : Items.AIR;
            case ITEM -> (Item)BuiltInRegistries.ITEM.getValue(i);
            default -> entity(i);
         };
         return it != null && it != Items.AIR ? new ItemStack(it) : ItemStack.EMPTY;
      });
   }

   private static Item block(Block b, Identifier id) {
      Item i = b.asItem();
      if (i != Items.AIR) {
         return i;
      }

      return switch (id.getPath()) {
         case "water" -> Items.WATER_BUCKET;
         case "lava" -> Items.LAVA_BUCKET;
         case "powder_snow" -> Items.POWDER_SNOW_BUCKET;
         case "fire", "soul_fire" -> Items.FLINT_AND_STEEL;
         case "cave_vines", "cave_vines_plant" -> Items.GLOW_BERRIES;
         case "bamboo_sapling" -> Items.BAMBOO;
         case "nether_portal" -> Items.OBSIDIAN;
         default -> Items.AIR;
      };
   }

   private static Item entity(Identifier id) {
      if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
         return Items.AIR;
      }

//#if >=26.0
      Item e = SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.getValue(id)).map(Holder::value).orElse(null);
//#else
      Item e = SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.getValue(id));
//#endif
      if (e != null) {
         return e;
      }

      if (BuiltInRegistries.ITEM.containsKey(id)) {
         return BuiltInRegistries.ITEM.getValue(id);
      }

      return switch (id.getPath()) {
         case "player" -> Items.PLAYER_HEAD;
         case "item" -> Items.CHEST;
         case "ender_dragon" -> Items.DRAGON_HEAD;
         case "wither" -> Items.NETHER_STAR;
         case "experience_orb" -> Items.EXPERIENCE_BOTTLE;
         case "fishing_bobber" -> Items.FISHING_ROD;
         case "falling_block" -> Items.SAND;
         case "fireball", "small_fireball" -> Items.FIRE_CHARGE;
//#if >=26.0
         case "lightning_bolt" -> (Item)Items.LIGHTNING_ROD.weathering().unaffected();
//#else
         case "lightning_bolt" -> Items.LIGHTNING_ROD;
//#endif
         default -> Items.AIR;
      };
   }

   static int color(String id) {
      return Color.HSBtoRGB((id.hashCode() & 1023) / 1023.0F, 0.45F, 0.85F) | 0xFF000000;
   }

   static List<String> all(Setting.Kind k) {
      List<String> l = new ArrayList<>();

      (switch (k) {
         case BLOCK -> BuiltInRegistries.BLOCK;
         case ITEM -> BuiltInRegistries.ITEM;
         default -> BuiltInRegistries.ENTITY_TYPE;
      }).keySet().forEach(i -> {
         if (!i.getPath().equals("air") && !i.getPath().endsWith("_air")) {
            l.add(i.toString());
         }
      });
      return l;
   }
}
