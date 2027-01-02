package methodclient.mixer;

import methodclient.core.Lang;
import methodclient.util.Compat;
import methodclient.render.Theme;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.NativeImage.Format;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

public class MixerScreen extends Screen {
   private final int GOLD = Style.gold();
   private static final int WHITE = -1;
   private final int GRAY = Style.muted();
   private static final int DIM = -9408390;
   private final int PANEL = Style.panel();
   private static final int CARD = 1342177280;
   private final int LINE = Style.frame();
   private final int GREEN = Style.accent();
   private static final int RED = -34182;
   private static final int CELL = 20;
   private static final int TILE = 64;
   private static final int TILE_H = 84;
   private static final int GAP = 6;
   private final Screen parent;
   private final Map<Identifier, String> choices = new HashMap<>();
   private final Map<Identifier, String> names = new HashMap<>();
   private final Map<Identifier, ItemStack> stacks = new HashMap<>();
   private final Map<String, Identifier> previews = new HashMap<>();
   private final Map<Identifier, Integer> previewSize = new HashMap<>();
   private final List<MixerScreen.Hit> hits = new ArrayList<>();
   private static int previewCounter;
   private Packs.Index index;
   private List<Packs.Source> opened;
   private boolean loading;
   private boolean closed;
   private boolean building;
   private boolean onlyChanged = true;
   private String error;
   private String packName;
   private String query = "";
   private List<Packs.Entry> shown = List.of();
   private Packs.Entry selected;
   private double scroll;
   private double tileScroll;
   private String status = "";
   private int statusColor = Style.muted();
   private EditBox search;
   private EditBox nameBox;
   private Button filter;
   private Button takeAll;
   private Button clear;
   private Button make;
   private Button folder;
   private int gx;
   private int gy;
   private int gw;
   private int gh;
   private int px;
   private int py;
   private int pw;
   private int ph;

   public MixerScreen(Screen var1) {
      super(Component.literal("Item Mixer"));
      this.parent = var1;
      Config var2 = Config.load();
      this.packName = var2.name;
      var2.choices.forEach((var1x, var2x) -> {
         Identifier var3 = Identifier.tryParse(var1x);
         if (var3 != null) {
            this.choices.put(var3, var2x);
         }
      });
   }

   @Override
   protected void init() {
      int var1 = Math.max(150, (this.width - 24) * 9 / 20);
      this.gx = 8;
      this.gy = 48;
      this.gw = var1;
      this.gh = this.height - this.gy - 34;
      this.px = this.gx + this.gw + 8;
      this.py = this.gy;
      this.pw = this.width - this.px - 8;
      this.ph = this.gh;
      this.search = new EditBox(this.font, this.gx, 25, this.gw - 80, 18, Component.literal(Lang.t("Item suchen")));
      this.search.setHint(Component.literal(Lang.t("Item suchen")).withColor(-9408390));
      this.search.setValue(this.query);
      this.search.setResponder(var1x -> {
         this.query = var1x;
         this.scroll = 0.0;
         this.refilter();
      });
      Style.field(this.search);
      this.addRenderableWidget(this.search);
      this.filter = this.addRenderableWidget(
         Style.builder(this.filterText(), var1x -> {
               this.onlyChanged = !this.onlyChanged;
               var1x.setMessage(this.filterText());
               this.scroll = 0.0;
               this.refilter();
            })
            .bounds(this.gx + this.gw - 76, 24, 76, 20)
            .tooltip(Tooltip.create(Component.literal(Lang.t("Nur Items zeigen, die mindestens ein Pack ändert, oder alle"))))
            .build()
      );
      this.nameBox = new EditBox(this.font, this.width - 8 - 120, 25, 120, 18, Component.literal(Lang.t("Name des Packs")));
      this.nameBox.setMaxLength(40);
      this.nameBox.setValue(this.packName);
      this.nameBox.setResponder(var1x -> this.packName = var1x);
      Style.field(this.nameBox);
      this.addRenderableWidget(this.nameBox);
      int var2 = this.height - 26;
      this.clear = this.addRenderableWidget(Style.builder(Component.literal(Lang.t("Auswahl leeren")), var1x -> {
         this.choices.clear();
         this.saveConfig();
         this.defaultStatus();
      }).bounds(8, var2, 90, 20).build());
      this.addRenderableWidget(Style.builder(Component.literal(Lang.t("Fertig")), var1x -> this.onClose()).bounds(this.width - 78, var2, 70, 20).build());
      this.make = this.addRenderableWidget(
         Style.builder(Component.literal(Lang.t("Pack bauen")), var1x -> this.build())
            .bounds(this.width - 78 - 96, var2, 90, 20)
            .tooltip(Tooltip.create(Component.literal(Lang.t("Macht aus deiner Auswahl einen Pack im Ordner resourcepacks und schaltet ihn an"))))
            .build()
      );
      this.takeAll = this.addRenderableWidget(
         Style.builder(Component.literal(Lang.t("Alles aus diesem Pack")), var1x -> this.takeAll())
            .bounds(this.px + 8, this.py + this.ph - 26, Math.min(220, this.pw - 16), 20)
            .tooltip(Tooltip.create(Component.literal(Lang.t("Nimmt jedes Item, das dieser Pack ändert"))))
            .build()
      );
      this.folder = this.addRenderableWidget(
         Style.builder(Component.literal(Lang.t("Ordner öffnen")), var1x -> Compat.open(this.minecraft.getResourcePackDirectory()))
            .bounds(this.width / 2 - 50, this.height / 2 + 12, 100, 20)
            .build()
      );
      if (this.index == null && !this.loading && this.error == null) {
         this.load();
      }

      this.refilter();
      if (this.status.isEmpty()) {
         this.defaultStatus();
      }

      this.updateWidgets();
   }

   private Component filterText() {
      return Component.literal(Lang.t(this.onlyChanged ? "Nur geänderte" : "Alle Items"));
   }

   private void load() {
      this.loading = true;
      Packs.Source var1 = Packs.vanilla(this.minecraft);
      this.opened = Packs.open(this.minecraft, "file/" + Config.cleanName(this.packName));
      List var2 = this.opened;
      CompletableFuture.<Packs.Index>supplyAsync(() -> Packs.scan(var1, var2), Util.backgroundExecutor()).whenCompleteAsync((var2x, var3) -> {
         this.loading = false;
         if (this.closed) {
            if (var2x != null) {
               var2x.close();
            } else {
               Packs.close(var2);
            }
         } else if (var3 == null) {
            this.index = var2x;
            int var4 = this.choices.size();
            this.choices.entrySet().removeIf(var1xx -> !var2x.byId.containsKey(var1xx.getKey()) || var2x.source(var1xx.getValue()) == null);
            this.refilter();
            int var5 = var4 - this.choices.size();
            if (var5 > 0) {
               this.status(Lang.f(var5 == 1 ? "%s Item entfernt: sein Pack fehlt." : "%s Items entfernt: ihr Pack fehlt.", var5), Style.muted());
            } else {
               this.defaultStatus();
            }
         } else {
            Throwable var6 = var3 instanceof CompletionException && var3.getCause() != null ? var3.getCause() : var3;
            this.error = Lang.f("Fehler beim Lesen der Packs: %s", var6.getMessage());
            ItemMixer.LOG.error("Packs lesen", var6);
            Packs.close(var2);
         }
      }, this.minecraft);
   }

   private void refilter() {
      if (this.index == null) {
         this.shown = List.of();
      } else {
         String var1 = this.query.trim().toLowerCase(Locale.ROOT);
         ArrayList var2 = new ArrayList();

         for (Packs.Entry var4 : this.index.entries) {
            if ((!this.onlyChanged || !var4.variants.isEmpty() || this.choices.containsKey(var4.id))
               && (var1.isEmpty() || this.name(var4).toLowerCase(Locale.ROOT).contains(var1) || var4.id.getPath().contains(var1))) {
               var2.add(var4);
            }
         }

         this.shown = var2;
         if (this.selected == null && !var2.isEmpty()) {
            this.selected = (Packs.Entry)var2.getFirst();
         }
      }
   }

   private void updateWidgets() {
      boolean var1 = this.index != null && !this.index.packs.isEmpty();
      Compat.visible(var1, this.search, this.filter, this.clear, this.make);
      Compat.visible(this.index != null && this.index.packs.isEmpty(), this.folder);
      this.clear.active = var1 && !this.choices.isEmpty() && !this.building;
      this.make.active = var1 && !this.choices.isEmpty() && !this.building;
      String var2 = this.selected == null ? null : this.choices.get(this.selected.id);
      Compat.visible(var1 && var2 != null && !var2.equals("vanilla"), this.takeAll);
      this.takeAll.active = !this.building;
      if (Compat.isVisible(this.takeAll)) {
         String var3 = this.sourceName(var2);
         String var4 = Lang.f("Alles aus „%s“", var3);
         if (this.font.width(var4) > this.takeAll.getWidth() - 10) {
            var4 = Lang.f("Alles aus „%s“", this.font.plainSubstrByWidth(var3, this.takeAll.getWidth() - 10 - this.font.width(Lang.f("Alles aus „%s“", "…"))) + "…");
         }

         this.takeAll.setMessage(Component.literal(var4));
      }
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
      Style.background(var1, this.width, this.height);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
      this.hits.clear();
      this.updateWidgets();
      var1.text(this.font, Component.literal("Item Mixer").withStyle(ChatFormatting.BOLD), 8, 9, Style.gold());
      var1.text(this.font, Lang.t("Name des Packs"), this.nameBox.getX(), 14, Style.muted());
      if (this.index == null) {
         String var5 = this.error != null ? this.error : Lang.t("Packs werden gelesen …");
         var1.centeredText(
            this.font, this.font.plainSubstrByWidth(var5, this.width - 20), this.width / 2, this.height / 2 - 4, this.error != null ? -34182 : Style.muted()
         );
      } else if (this.index.packs.isEmpty()) {
         var1.centeredText(this.font, Lang.t("Keine Texturpakete gefunden"), this.width / 2, this.height / 2 - 24, -1);
         var1.centeredText(
            this.font,
            this.font.plainSubstrByWidth(Lang.t("Lege deine Packs in den Ordner resourcepacks und öffne den Item Mixer neu."), this.width - 20),
            this.width / 2,
            this.height / 2 - 10,
            Style.muted()
         );
      } else {
         this.grid(var1, var2, var3);
         this.panel(var1, var2, var3);
         int var10 = 106;
         int var6 = this.make.getX() - 8;
         List var7 = this.font.split(Component.literal(this.status), Math.max(20, var6 - var10));
         int var8 = var7.size() > 1 ? this.height - 25 : this.height - 20;

         for (int var9 = 0; var9 < Math.min(2, var7.size()); var9++) {
            var1.text(
               this.font,
               (FormattedCharSequence)var7.get(var9),
               (var10 + var6 - this.font.width((FormattedCharSequence)var7.get(var9))) / 2,
               var8 + var9 * 10,
               this.statusColor
            );
         }
      }

      super.extractRenderState(var1, var2, var3, var4);
   }

   private void grid(GuiGraphicsExtractor var1, int var2, int var3) {
      Style.box(var1, this.gx, this.gy, this.gw, this.gh);
      int var4 = Math.max(1, (this.gw - 10) / 20);
      int var5 = (this.shown.size() + var4 - 1) / var4;
      int var6 = this.gh - 8;
      int var7 = Math.max(0, var5 * 20 - var6);
      this.scroll = Math.max(0.0, Math.min(this.scroll, var7));
      int var8 = this.gx + 5 + (this.gw - 10 - var4 * 20) / 2;
      int var9 = this.gy + 4 - (int)this.scroll;
      boolean var10 = var2 >= this.gx && var3 >= this.gy && var2 < this.gx + this.gw && var3 < this.gy + this.gh;
      Packs.Entry var11 = null;
      int var12 = Math.max(0, (int)this.scroll / 20 * var4);
      int var13 = Math.min(this.shown.size(), var12 + (var6 / 20 + 2) * var4);
      var1.enableScissor(this.gx + 1, this.gy + 1, this.gx + this.gw - 1, this.gy + this.gh - 1);

      for (int var14 = var12; var14 < var13; var14++) {
         Packs.Entry var15 = this.shown.get(var14);
         int var16 = var8 + var14 % var4 * 20;
         int var17 = var9 + var14 / var4 * 20;
         boolean var18 = var10 && var2 >= var16 && var3 >= var17 && var2 < var16 + 20 && var3 < var17 + 20;
         if (var15 == this.selected) {
            var1.fill(var16, var17, var16 + 20, var17 + 20, Style.alpha(Style.accent(), 0.33F));
            var1.outline(var16, var17, 20, 20, Style.gold());
         } else if (var18) {
            var1.fill(var16, var17, var16 + 20, var17 + 20, 822083583);
         }

         this.icon(var1, var15, var16 + 2, var17 + 2, 16);
         if (this.choices.containsKey(var15.id)) {
            var1.fill(var16 + 20 - 6, var17 + 1, var16 + 20 - 1, var17 + 6, -16777216);
            var1.fill(var16 + 20 - 5, var17 + 2, var16 + 20 - 2, var17 + 5, Style.accent());
         }

         if (var18) {
            var11 = var15;
         }

         Packs.Entry var19 = var15;
         this.hits
            .add(new MixerScreen.Hit(var16, var17, 20, 20, this.gx + 1, this.gy + 1, this.gx + this.gw - 1, this.gy + this.gh - 1, () -> this.select(var19)));
      }

      var1.disableScissor();
      if (var7 > 0) {
         int var20 = Math.max(14, var6 * var6 / (var5 * 20));
         int var23 = this.gy + 4 + (int)((var6 - var20) * (this.scroll / var7));
         var1.fill(this.gx + this.gw - 4, var23, this.gx + this.gw - 2, var23 + var20, Style.alpha(Style.gold(), 0.55F));
      }

      if (this.shown.isEmpty()) {
         String var21 = Lang.t(!this.query.isBlank() ? "Nichts gefunden" : "Keins deiner Packs ändert ein Item");
         var1.centeredText(this.font, this.font.plainSubstrByWidth(var21, this.gw - 8), this.gx + this.gw / 2, this.gy + this.gh / 2 - 4, Style.muted());
      }

      if (var11 != null) {
         ArrayList var22 = new ArrayList();
         var22.add(Component.literal(this.name(var11)));
         String var24 = this.choices.get(var11.id);
         int var25 = var11.variants.size();
         if (var24 != null) {
            var22.add(Component.literal(Lang.f("Kommt aus: %s", this.sourceName(var24))).withColor(Style.accent()));
         } else {
            var22.add(
               Component.literal(var25 == 0 ? Lang.t("Kein Pack ändert es") : (var25 == 1 ? Lang.t("1 Pack ändert es") : Lang.f("%s Packs ändern es", var25))).withColor(Style.muted())
            );
         }

         var1.setComponentTooltipForNextFrame(this.font, var22, var2, var3);
      }
   }

   private void panel(GuiGraphicsExtractor var1, int var2, int var3) {
      Style.box(var1, this.px, this.py, this.pw, this.ph);
      if (this.selected == null) {
         var1.centeredText(this.font, Lang.t("Wähle links ein Item"), this.px + this.pw / 2, this.py + this.ph / 2 - 4, Style.muted());
      } else {
         String var4 = this.choices.get(this.selected.id);
         this.icon(var1, this.selected, this.px + 8, this.py + 8, 16);
         var1.text(this.font, this.font.plainSubstrByWidth(this.name(this.selected), this.pw - 40), this.px + 30, this.py + 8, -1);
         String var5 = var4 == null ? Lang.t("Bleibt so, wie es jetzt aussieht") : Lang.f("Kommt aus: %s", this.sourceName(var4));
         var1.text(this.font, this.font.plainSubstrByWidth(var5, this.pw - 40), this.px + 30, this.py + 19, var4 == null ? Style.muted() : Style.accent());
         List var6 = this.tiles(this.selected);
         int var7 = this.px + 8;
         int var8 = this.py + 36;
         int var9 = this.pw - 16;
         int var10 = this.ph - 36 - (Compat.isVisible(this.takeAll) ? 34 : 8);
         int var11 = Math.max(1, (var9 + 6) / 70);
         int var12 = (var6.size() + var11 - 1) / var11;
         int var13 = Math.max(0, var12 * 90 - 6 - var10);
         this.tileScroll = Math.max(0.0, Math.min(this.tileScroll, var13));
         boolean var14 = var2 >= var7 && var3 >= var8 && var2 < var7 + var9 && var3 < var8 + var10;
         var1.enableScissor(var7, var8, var7 + var9, var8 + var10);

         for (int var15 = 0; var15 < var6.size(); var15++) {
            MixerScreen.Tile var16 = (MixerScreen.Tile)var6.get(var15);
            int var17 = var7 + var15 % var11 * 70;
            int var18 = var8 + var15 / var11 * 90 - (int)this.tileScroll;
            if (var18 <= var8 + var10 && var18 + 84 >= var8) {
               boolean var19 = Objects.equals(var4, var16.src());
               boolean var20 = var14 && var2 >= var17 && var3 >= var18 && var2 < var17 + 64 && var3 < var18 + 84;
               var1.fill(var17, var18, var17 + 64, var18 + 84, var19 ? Style.alpha(Style.gold(), 0.3F) : (var20 ? 956301311 : 1342177280));
               var1.outline(var17, var18, 64, 84, var19 ? Style.gold() : (var20 ? Style.text() : Style.frame()));
               int var21 = var17 + 8;
               int var22 = var18 + 6;
               var1.fill(var21, var22, var21 + 48, var22 + 48, Style.alpha(Theme.deep(), 1.0F));
               if (var16.src() == null) {
                  this.icon(var1, this.selected, var21, var22, 48);
               } else {
                  Identifier var23 = this.preview(var16.variant());
                  if (var23 != null) {
                     int var24 = this.previewSize.getOrDefault(var23, 16);
                     var1.blit(RenderPipelines.GUI_TEXTURED, var23, var21, var22, 0.0F, 0.0F, 48, 48, var24, var24, var24, var24);
                  } else {
                     var1.centeredText(this.font, "?", var21 + 24, var22 + 20, -9408390);
                  }
               }

               List var28 = this.font.split(Component.literal(var16.label()), 58);

               for (int var29 = 0; var29 < Math.min(2, var28.size()); var29++) {
                  FormattedCharSequence var25 = (FormattedCharSequence)var28.get(var29);
                  var1.text(this.font, var25, var17 + (64 - this.font.width(var25)) / 2, var18 + 58 + var29 * 10, var19 ? Style.gold() : -1);
               }

               if (var20) {
                  var1.setTooltipForNextFrame(this.font, Component.literal(tip(var16)), var2, var3);
               }

               this.hits.add(new MixerScreen.Hit(var17, var18, 64, 84, var7, var8, var7 + var9, var8 + var10, () -> this.choose(var16)));
            }
         }

         var1.disableScissor();
         if (var13 > 0) {
            int var26 = Math.max(14, var10 * var10 / (var12 * 90));
            int var27 = var8 + (int)((var10 - var26) * (this.tileScroll / var13));
            var1.fill(this.px + this.pw - 4, var27, this.px + this.pw - 2, var27 + var26, Style.alpha(Style.gold(), 0.55F));
         }
      }
   }

   private List<MixerScreen.Tile> tiles(Packs.Entry var1) {
      ArrayList var2 = new ArrayList();
      var2.add(new MixerScreen.Tile(Lang.t("Wie jetzt"), null, null));
      var2.add(new MixerScreen.Tile("Minecraft", "vanilla", var1.original));

      for (Packs.Variant var4 : var1.variants) {
         var2.add(new MixerScreen.Tile(var4.src().name, var4.src().id, var4));
      }

      return var2;
   }

   private static String tip(MixerScreen.Tile var0) {
      if (var0.src() == null) {
         return Lang.t("Nicht in den Pack: das Item bleibt so, wie deine anderen Packs es zeigen");
      } else {
         return var0.src().equals("vanilla")
            ? Lang.t("Das normale Aussehen aus Minecraft")
            : var0.label() + (var0.variant() != null && var0.variant().from() != var0.variant().src() ? " " + Lang.t("(anderes Modell, gleiches Bild)") : "");
      }
   }

   private Identifier preview(Packs.Variant var1) {
      if (var1 != null && var1.tex() != null) {
         String var2 = var1.from().id + "|" + var1.tex();
         if (this.previews.containsKey(var2)) {
            return this.previews.get(var2);
         }

         Packs.Tex var3 = Packs.texture(var1.from(), var1.tex());
         return this.load(var2, var3 == null ? null : var3.png());
      } else {
         return null;
      }
   }

   private Identifier load(String var1, byte[] var2) {
      Identifier var3 = null;

      try {
         if (var2 != null) {
            NativeImage var4 = NativeImage.read(Format.RGBA, new ByteArrayInputStream(var2));
            int var5 = Math.min(var4.getWidth(), var4.getHeight());
            if (var4.getWidth() != var4.getHeight()) {
               NativeImage var6 = new NativeImage(var5, var5, true);
               var4.copyRect(var6, 0, 0, 0, 0, var5, var5, false, false);
               var4.close();
               var4 = var6;
            }

            var3 = Identifier.fromNamespaceAndPath("itemmixer", "vorschau/" + previewCounter++);
            Compat.texture(var3, "Item Mixer Vorschau", var4);
            this.previewSize.put(var3, var5);
         }
      } catch (Exception var7) {
         ItemMixer.LOG.warn("Vorschau {} geht nicht", var1, var7);
         var3 = null;
      }

      this.previews.put(var1, var3);
      return var3;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
      if (super.mouseClicked(var1, var2)) {
         return true;
      }

      if (var1.button() == 0 && this.index != null) {
         double var3 = var1.x();
         double var5 = var1.y();

         for (int var7 = this.hits.size() - 1; var7 >= 0; var7--) {
            MixerScreen.Hit var8 = this.hits.get(var7);
            if (var3 >= var8.x()
               && var5 >= var8.y()
               && var3 < var8.x() + var8.w()
               && var5 < var8.y() + var8.h()
               && var3 >= var8.cx0()
               && var5 >= var8.cy0()
               && var3 < var8.cx1()
               && var5 < var8.cy1()) {
               var8.run().run();
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   @Override
   public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
      if (this.index != null && var1 >= this.gx && var1 < this.gx + this.gw && var3 >= this.gy && var3 < this.gy + this.gh) {
         this.scroll -= var7 * 20.0 * 2.0;
         return true;
      } else if (this.index != null && var1 >= this.px && var1 < this.px + this.pw && var3 >= this.py && var3 < this.py + this.ph) {
         this.tileScroll -= var7 * 30.0;
         return true;
      } else {
         return super.mouseScrolled(var1, var3, var5, var7);
      }
   }

   private void select(Packs.Entry var1) {
      if (this.selected != var1) {
         this.selected = var1;
         this.tileScroll = 0.0;
      }

      this.click();
   }

   private void choose(MixerScreen.Tile var1) {
      if (this.selected != null && !this.building) {
         if (var1.src() != null && !var1.src().equals(this.choices.get(this.selected.id))) {
            this.choices.put(this.selected.id, var1.src());
         } else {
            this.choices.remove(this.selected.id);
         }

         this.click();
         this.saveConfig();
         this.defaultStatus();
      }
   }

   private void takeAll() {
      String var1 = this.selected == null ? null : this.choices.get(this.selected.id);
      if (var1 != null && this.index != null && !var1.equals("vanilla")) {
         int var2 = 0;

         for (Packs.Entry var4 : this.index.entries) {
            if (var4.variant(var1) != null) {
               this.choices.put(var4.id, var1);
               var2++;
            }
         }

         this.click();
         this.saveConfig();
         this.status(Lang.f(var2 == 1 ? "%s Item aus „%s“ gewählt." : "%s Items aus „%s“ gewählt.", var2, this.sourceName(var1)), Style.accent());
      }
   }

   private void build() {
      if (!this.building && this.index != null && !this.choices.isEmpty()) {
         this.building = true;
         this.status(Lang.t("Pack wird gebaut …"), Style.muted());
         String var1 = Config.cleanName(this.packName);
         TreeMap var2 = new TreeMap<>(this.choices);
         Path var3 = this.minecraft.getResourcePackDirectory();
         Packs.Index var4 = this.index;
         this.saveConfig();
         CompletableFuture.<Builder.Result>supplyAsync(() -> {
            try {
               return Builder.build(var4, var1, var2, var3);
            } catch (Exception var5) {
               throw new CompletionException(var5);
            }
         }, Util.backgroundExecutor()).whenCompleteAsync((var2x, var3x) -> {
            this.building = false;
            if (this.closed) {
               var4.close();
            }

            if (var3x == null) {
               this.activate(var2x);
            } else {
               Throwable var4x = var3x instanceof CompletionException && var3x.getCause() != null ? var3x.getCause() : var3x;
               this.status(Lang.f("Fehler: %s", var4x.getMessage()), -34182);
               ItemMixer.LOG.error("Pack bauen", var4x);
            }
         }, this.minecraft);
      }
   }

   private void activate(Builder.Result var1) {
      PackRepository var2 = this.minecraft.getResourcePackRepository();
      var2.reload();
      if (!var2.isAvailable(var1.packId())) {
         this.status(Lang.f("Pack gebaut, aber Minecraft findet ihn nicht: %s", var1.folder()), -34182);
      } else {
         ArrayList var3 = new ArrayList<>(var2.getSelectedIds());
         ArrayList var4 = new ArrayList(var3);
         var4.remove(var1.packId());
         var4.add(var1.packId());
         var2.setSelected(var4);
         boolean var5 = var3.equals(new ArrayList<>(var2.getSelectedIds()));
         this.minecraft.options.updateResourcePacks(var2);
         if (var5) {
            this.minecraft.reloadResourcePacks();
         }

         String var6 = Lang.f(var1.items() == 1 ? "„%s“ ist an (%s Item)." : "„%s“ ist an (%s Items).", var1.folder(), var1.items());
         if (!var1.notes().isEmpty()) {
            var6 = var6 + " " + Lang.f("%s fehlten.", var1.notes().size());
         }

         this.status(var6, Style.accent());
      }
   }

   private void click() {
      this.minecraft.getSoundManager().play(Compat.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F));
   }

   private void status(String var1, int var2) {
      this.status = var1;
      this.statusColor = var2;
   }

   private void defaultStatus() {
      if (this.choices.isEmpty()) {
         this.status(Lang.t("Item anklicken, dann rechts wählen."), Style.muted());
      } else {
         this.status(Lang.f(this.choices.size() == 1 ? "%s Item gewählt." : "%s Items gewählt.", this.choices.size()), Style.muted());
      }
   }

   private void saveConfig() {
      Config.save(this.packName, this.choices);
   }

   private String sourceName(String var1) {
      if (this.index != null && var1 != null) {
         Packs.Source var2 = this.index.source(var1);
         return var2 == null ? var1 : var2.name;
      } else {
         return String.valueOf(var1);
      }
   }

   private ItemStack stack(Packs.Entry var1) {
      return this.stacks.computeIfAbsent(var1.id, var1x -> new ItemStack(var1.item));
   }

   private String name(Packs.Entry var1) {
      return this.names.computeIfAbsent(var1.id, var1x -> Component.translatable(var1.item.getDescriptionId()).getString());
   }

   private static boolean drawable(Packs.Entry var0) {
      return var0.item.builtInRegistryHolder().areComponentsBound();
   }

   private void icon(GuiGraphicsExtractor var1, Packs.Entry var2, int var3, int var4, int var5) {
      if (drawable(var2)) {
         if (var5 == 16) {
            var1.item(this.stack(var2), var3, var4);
         } else {
            var1.pose().pushMatrix();
            var1.pose().translate(var3, var4);
            var1.pose().scale(var5 / 16.0F, var5 / 16.0F);
            var1.item(this.stack(var2), 0, 0);
            var1.pose().popMatrix();
         }
      } else {
         Identifier var6 = this.current(var2);
         if (var6 != null) {
            int var7 = this.previewSize.getOrDefault(var6, 16);
            var1.blit(RenderPipelines.GUI_TEXTURED, var6, var3, var4, 0.0F, 0.0F, var5, var5, var7, var7, var7, var7);
         }
      }
   }

   private Identifier current(Packs.Entry var1) {
      if (var1.original != null && var1.original.tex() != null) {
         String var2 = "jetzt|" + var1.original.tex();
         if (this.previews.containsKey(var2)) {
            return this.previews.get(var2);
         }

         byte[] var3 = null;

         try {
            Optional var4 = this.minecraft.getResourceManager().getResource(Packs.texFile(var1.original.tex()));
            if (var4.isPresent()) {
               try (InputStream var5 = ((Resource)var4.get()).open()) {
                  var3 = var5.readAllBytes();
               }
            }
         } catch (Exception var10) {
         }

         return this.load(var2, var3);
      } else {
         return null;
      }
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.closed = true;
      this.saveConfig();

      for (Identifier var2 : this.previews.values()) {
         if (var2 != null) {
            Compat.release(var2);
         }
      }

      this.previews.clear();
      this.previewSize.clear();
      if (!this.loading && !this.building) {
         if (this.index != null) {
            this.index.close();
         } else if (this.opened != null) {
            Packs.close(this.opened);
         }
      }
   }

   public boolean ready() {
      return this.index != null && !this.loading;
   }

   public boolean busy() {
      return this.loading || this.building;
   }

   public Packs.Index index() {
      return this.index;
   }

   public String statusText() {
      return this.status;
   }

   public Map<Identifier, String> choices() {
      return this.choices;
   }

   public void testSelect(Identifier var1) {
      if (this.index != null && this.index.byId.containsKey(var1)) {
         this.selected = this.index.byId.get(var1);
         this.tileScroll = 0.0;
      }
   }

   public void testBuild(String var1) {
      this.packName = var1;
      if (this.nameBox != null) {
         this.nameBox.setValue(var1);
      }

      this.build();
   }

   private record Hit(int x, int y, int w, int h, int cx0, int cy0, int cx1, int cy1, Runnable run) {
   }

   private record Tile(String label, String src, Packs.Variant variant) {
   }
}
