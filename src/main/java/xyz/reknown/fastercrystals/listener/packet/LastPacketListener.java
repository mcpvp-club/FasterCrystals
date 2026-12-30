/*
 * Copyright (C) 2023-2026 Jyguy
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package xyz.reknown.fastercrystals.listener.packet;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.SimplePacketListenerAbstract;
import com.github.retrooper.packetevents.event.simple.PacketPlayReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NonNull;
import xyz.reknown.fastercrystals.FasterCrystals;
import xyz.reknown.fastercrystals.api.FasterCrystalsAPI;
import xyz.reknown.fastercrystals.enums.AnimPackets;
import xyz.reknown.fastercrystals.repository.UserRepository;
import xyz.reknown.fastercrystals.user.CUser;

public class LastPacketListener extends SimplePacketListenerAbstract {

    private final UserRepository userRepository;

    public LastPacketListener() {
        // Ensure AnimationListener runs first, see below
        super(PacketListenerPriority.MONITOR);
        this.userRepository = FasterCrystals.getInstance().getUserRepository();
    }

    @Override
    public void onPacketPlayReceive(@NonNull PacketPlayReceiveEvent event) {
        if (!FasterCrystalsAPI.isAvailable()) return;

        Player player = event.getPlayer();
        if (player == null) return;
        CUser cUser = userRepository.get(player);
        if (cUser == null) return;

        AnimPackets animPacket = getAnimPacket(event);

        // Dropping order is ANIMATION -> WINDOW_CLICK (unlike other actions where ANIMATION is last)
        // So, need to ensure ANIMATION is not processed in the *main thread* if the following packet is inv dropping
        // Even if this is MONITOR priority, it will run before the main thread task in AnimationListener
        if (cUser.getLastPacket() == AnimPackets.ANIMATION) {
            // Ignore anim if the following packet is inventory dropping or a creative action
            cUser.setIgnoreAnim(animPacket == AnimPackets.INV_DROP || animPacket == AnimPackets.CREATIVE_INV_ACTION);
        }

        // Still required for other actions (e.g. dropping without inventory)
        cUser.setLastPacket(animPacket);
    }

    private AnimPackets getAnimPacket(PacketPlayReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION
                || event.getPacketType() == PacketType.Play.Client.PUNCH) {
            return AnimPackets.ANIMATION;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging wrapper = new WrapperPlayClientPlayerDigging(event);
            if (wrapper.getAction() == DiggingAction.DROP_ITEM
                    || wrapper.getAction() == DiggingAction.DROP_ITEM_STACK) {
                return AnimPackets.IGNORE;
            } else if (wrapper.getAction() == DiggingAction.START_DIGGING) {
                return AnimPackets.START_DIGGING;
            }
        } else if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow wrapper = new WrapperPlayClientClickWindow(event);
            // drop item w/ Q OR clicks outside inventory
            if (wrapper.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.THROW ||
                    (wrapper.getWindowClickType() == WrapperPlayClientClickWindow.WindowClickType.PICKUP
                            && wrapper.getSlot() == -999)) {
                return AnimPackets.INV_DROP;
            }
        } else if (event.getPacketType() == PacketType.Play.Client.CREATIVE_INVENTORY_ACTION) {
            return AnimPackets.CREATIVE_INV_ACTION;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT
                || event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
            return AnimPackets.IGNORE;
        } else if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                return AnimPackets.ATTACK;
            }
        } else if (event.getPacketType() == PacketType.Play.Client.ATTACK) {
            return AnimPackets.ATTACK;
        }

        return AnimPackets.MISC;
    }
}
