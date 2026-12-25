package pl.autootchlan;

import java.util.regex.Pattern;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class AutoOtchlan implements ClientModInitializer {
    private static final Pattern OTWARCIE =
        Pattern.compile("otch(l|ł)a(n|ń).*otwart", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final int STRZALA = 51; // rzad 6, miejsce 7

    private boolean wlaczony = false;
    private int czekanie = 0;
    private int zmianaStrony = 0;
    private int strony = 0;
    private int slot = 0;
    private int przerwa = 0;
    private ChestMenu menu = null;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
            dispatcher.register(ClientCommandManager.literal("autootchlan").executes(ctx -> {
                wlaczony = !wlaczony;
                menu = null;
                czekanie = 0;
                ctx.getSource().sendFeedback(Component.literal(
                    "Auto otchlan: " + (wlaczony ? "WLACZONY" : "WYLACZONY")));
                return 1;
            })));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            Minecraft mc = Minecraft.getInstance();
            if (wlaczony && !overlay && czekanie == 0 && menu == null && mc.player != null
                    && mc.screen == null && OTWARCIE.matcher(message.getString()).find()) {
                czekanie = 100;
                mc.player.connection.sendCommand("otchlan");
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null) { menu = null; czekanie = 0; return; }
        if (czekanie > 0) {
            czekanie--;
            if (mc.player.containerMenu instanceof ChestMenu chest) {
                menu = chest;
                slot = 0;
                strony = 0;
                zmianaStrony = 0;
                przerwa = 5;
                czekanie = 0;
            }
            return;
        }
        if (menu == null) return;
        if (mc.player.containerMenu != menu) {
            if (zmianaStrony > 0 && mc.player.containerMenu instanceof ChestMenu nowe) {
                menu = nowe;
                slot = 0;
                przerwa = 5;
                zmianaStrony = 0;
            } else if (zmianaStrony > 0) {
                zmianaStrony--;
            } else {
                menu = null;
            }
            return;
        }
        if (przerwa > 0) { przerwa--; return; }
        zmianaStrony = 0;

        // tylko srodek: rzedy 2-5, miejsca 2-8
        while (slot < 45 && (slot < 9 || slot % 9 == 0 || slot % 9 == 8
                || !menu.getSlot(slot).hasItem())) slot++;

        if (slot < 45) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, 1, ClickType.THROW, mc.player);
            slot++;
            przerwa = 1;
            return;
        }

        ItemStack strzala = menu.getRowCount() == 6 ? menu.getSlot(STRZALA).getItem() : ItemStack.EMPTY;
        boolean jestStrzala = strzala.is(Items.ARROW) || strzala.is(Items.TIPPED_ARROW)
                || strzala.is(Items.SPECTRAL_ARROW);
        if (jestStrzala && strony < 20) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, STRZALA, 0, ClickType.PICKUP, mc.player);
            strony++;
            slot = 0;
            przerwa = 10;
            zmianaStrony = 40;
            return;
        }
        mc.player.closeContainer();
        menu = null;
    }
}
