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

public class AutoOtchlan implements ClientModInitializer {
    private static final Pattern OTWARCIE =
        Pattern.compile("otch(l|ł)a(n|ń).*otwart", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private boolean wlaczony = false;
    private int czekanie = 0; // ticki na otwarcie menu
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
                przerwa = 3;
                czekanie = 0;
            }
            return;
        }
        if (menu == null) return;
        if (mc.player.containerMenu != menu) { menu = null; return; }
        if (przerwa > 0) { przerwa--; return; }

        int rozmiar = menu.getRowCount() * 9;
        while (slot < rozmiar && (!menu.getSlot(slot).hasItem() || slot == 45 || slot == 49)) slot++;
        if (slot >= rozmiar) {
            mc.player.closeContainer();
            menu = null;
            return;
        }
        mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, 1, ClickType.THROW, mc.player);
        slot++;
        przerwa = 1; // 4 ticki = 0,2 s
    }
}
