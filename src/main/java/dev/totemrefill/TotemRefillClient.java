package dev.totemrefill;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class TotemRefillClient implements ClientModInitializer {

	public static final int DELAY_TICKS = 40;
	public static final int OPEN_WAIT_TICKS = 10;
	public static final int CLOSE_WAIT_TICKS = 2;

	private enum Phase { IDLE, WAIT_DELAY, WAIT_OPEN, WAIT_CLOSE }

	private Phase phase = Phase.IDLE;
	private int timer = 0;
	private int lastTotemCount = -1;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void reset() {
		phase = Phase.IDLE;
		timer = 0;
		lastTotemCount = -1;
	}

	private void onTick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.gameMode == null || !player.isAlive()) {
			reset();
			return;
		}

		int total = countTotems(player);

		if (phase == Phase.IDLE
				&& lastTotemCount >= 0
				&& total < lastTotemCount
				&& mc.gui.screen() == null
				&& player.getOffhandItem().isEmpty()) {
			phase = Phase.WAIT_DELAY;
			timer = DELAY_TICKS;
		}
		lastTotemCount = total;

		switch (phase) {
			case IDLE -> { }

			case WAIT_DELAY -> {
				if (!player.getOffhandItem().isEmpty()) {
					phase = Phase.IDLE;
					return;
				}
				if (timer > 0) {
					timer--;
					return;
				}
				if (mc.gui.screen() != null) {
					return;
				}
				if (findTotem(player) < 0) {
					phase = Phase.IDLE;
					return;
				}
				mc.gui.setScreen(new InventoryScreen(player));
				phase = Phase.WAIT_OPEN;
				timer = OPEN_WAIT_TICKS;
			}

			case WAIT_OPEN -> {
				if (!(mc.gui.screen() instanceof InventoryScreen)) {
					phase = Phase.IDLE;
					return;
				}
				if (timer > 0) {
					timer--;
					return;
				}
				int invIndex = findTotem(player);
				if (invIndex >= 0 && player.getOffhandItem().isEmpty()) {
					int menuSlot = invIndex < 9 ? 36 + invIndex : invIndex;
					mc.gameMode.handleContainerInput(
							player.inventoryMenu.containerId, menuSlot, 40, ContainerInput.SWAP, player);
				}
				phase = Phase.WAIT_CLOSE;
				timer = CLOSE_WAIT_TICKS;
			}

			case WAIT_CLOSE -> {
				if (timer > 0) {
					timer--;
					return;
				}
				if (mc.gui.screen() instanceof InventoryScreen) {
					player.closeContainer();
				}
				phase = Phase.IDLE;
			}
		}
	}

	private static int findTotem(LocalPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < 36; i++) {
			if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) {
				return i;
			}
		}
		return -1;
	}

	private static int countTotems(LocalPlayer player) {
		Inventory inv = player.getInventory();
		int count = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(Items.TOTEM_OF_UNDYING)) {
				count += s.getCount();
			}
		}
		ItemStack off = player.getOffhandItem();
		if (off.is(Items.TOTEM_OF_UNDYING)) {
			count += off.getCount();
		}
		return count;
	}
}
