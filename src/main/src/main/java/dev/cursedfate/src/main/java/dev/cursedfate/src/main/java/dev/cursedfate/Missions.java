package dev.cursedfate;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class Missions {
    private static final String[] NAMES = {"Exorcism Patrol", "Elite Target", "Night Watch"};

    private static int type(CompoundTag d) {
        return Math.floorMod(d.getInt("missionType"), NAMES.length);
    }

    private static int goal(CompoundTag d) {
        int rank = d.getInt("rank");
        return switch (type(d)) {
            case 1 -> 1 + rank / 2;  // hostile sorcerers
            case 2 -> 3 + rank;      // kills at night
            default -> 5 + rank * 2; // any hostile
        };
    }

    public static void onKill(ServerPlayer p, LivingEntity killed) {
        CompoundTag d = Progress.data(p);
        if (p.level().getGameTime() < d.getLong("missionAfter")) return;

        boolean counts = switch (type(d)) {
            case 1 -> killed instanceof Sorcerer;
            case 2 -> p.level().isNight();
            default -> true;
        };
        if (!counts) return;

        int before = d.getInt("missionKills");
        int now = Math.min(goal(d), before + 1);
        d.putInt("missionKills", now);
        if (now == goal(d) && before < now)
            Actions.message(p, "Mission complete! Claim it with /jjk mission");
    }

    public static void request(ServerPlayer p) {
        CompoundTag d = Progress.data(p);
        long time = p.level().getGameTime();
        long wait = d.getLong("missionAfter") - time;
        if (wait > 0) {
            Actions.message(p, "Next mission in " + (wait / 20 + 1) + "s");
            return;
        }
        if (d.getInt("missionKills") < goal(d)) {
            Actions.message(p, NAMES[type(d)] + ": " + d.getInt("missionKills") + " / " + goal(d));
            return;
        }

        int xp = (type(d) == 1 ? 400 : 250) + d.getInt("rank") * 100;
        Progress.award(p, xp);
        ItemStack reward = new ItemStack(CursedFate.FRAGMENT.get(), 3);
        if (!p.getInventory().add(reward)) p.drop(reward, false);

        d.putInt("missionKills", 0);
        d.putInt("missionType", p.getRandom().nextInt(NAMES.length));
        d.putLong("missionAfter", time + 1200); // 60 seconds
        Actions.message(p, "Reward claimed: +" + xp + " XP, +3 fragments");
    }
}
