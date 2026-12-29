package com.bending;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Bending.ID)
public final class ServerEvents {
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Network.sync(p, BendingData.get(p).element() == null);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            State.clear(p);
            BendingData.get(p).setChi(BendingData.MAX_CHI);
            Network.sync(p, false);
        }
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { Abilities.stopChannel(p); Network.sync(p, false); }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { Abilities.stopChannel(p); State.clear(p); }
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel l) TempBlocks.get(l).tick(l);
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        BendingData d = BendingData.get(p);
        if (d.element() == null) return;
        Abilities.tickChannel(p);
        State s = State.get(p);
        ServerLevel level = p.serverLevel();
        if (d.chi() < BendingData.MAX_CHI) d.setChi(d.chi() + 0.35f);
        if (p.onGround()) s.jumped = false;
        if (s.noFall > 0) s.noFall--;
        if (s.dash > 0) { s.dash--; Abilities.fx(level, Bending.P_FIRE.get(), p.position().add(0, 0.5, 0), 8, 0.25, 0.02); }
        if (s.shield > 0) {
            s.shield--;
            for (int i = 0; i < 4; i++) {
                double a = p.tickCount * 0.25 + i * Math.PI / 2;
                Abilities.fx(level, Bending.P_WATER.get(),
                        p.position().add(Math.cos(a) * 1.2, 0.4 + (i % 2) * 0.9, Math.sin(a) * 1.2), 2, 0.05, 0);
            }
        }
        if (s.armor > 0 && s.armor-- % 4 == 0)
            Abilities.fx(level, Bending.P_STONE.get(), p.position().add(0, 1, 0), 3, 0.35, 0);
        if (s.scooter > 0) {
            s.scooter--;
            Abilities.fx(level, Bending.P_AIR.get(), p.position().add(0, 0.2, 0), 8, 0.35, 0.02);
        }
        if (p.tickCount % 5 == 0) Network.sync(p, false);
    }

    public static void doubleJump(ServerPlayer p) {
        BendingData d = BendingData.get(p);
        State s = State.get(p);
        if (d.element() != Element.AIR || !d.unlocked(Ability.AIR_SCOOTER) || p.onGround()
                || p.isPassenger() || p.getAbilities().flying || p.isFallFlying() || s.jumped) return;
        s.jumped = true;
        p.fallDistance = 0;
        Abilities.fx(p.serverLevel(), Bending.P_AIR.get(), p.position(), 30, 0.4, 0.1);
        Abilities.sound(p.serverLevel(), p.position(), Element.AIR, false);
        // el cliente ya tiene la velocidad horizontal real
        Network.boost(p, 0.75);
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player p && !p.level().isClientSide
                && (BendingData.get(p).element() == Element.AIR || State.get(p).noFall > 0)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void impact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit
                && hit.getEntity() instanceof ServerPlayer p && State.get(p).shield > 0) {
            e.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
            Abilities.fx(p.serverLevel(), Bending.P_WATER.get(), e.getProjectile().position(), 20, 0.2, 0.1);
            e.getProjectile().discard();
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("bending").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("element", StringArgumentType.word())
                                .executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    String name = StringArgumentType.getString(c, "element");
                                    for (Element el : Element.values())
                                        if (el.id().equals(name)) {
                                            Abilities.stopChannel(p);
                                            BendingData.get(p).setElement(el);
                                            Network.sync(p, false);
                                            return 1;
                                        }
                                    c.getSource().sendFailure(Component.literal("fire, water, earth, air"));
                                    return 0;
                                }))));
    }
}
