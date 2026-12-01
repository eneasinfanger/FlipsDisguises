package ch.eneas.flipsdisguises.disguise.adapter.packet;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity;

import java.util.function.Consumer;

/** Mirrors the ender dragon's reversed yaw/pitch/head conventions so a disguised entity faces the right way. */
final class DragonAngles {

    private DragonAngles() {
    }

    static void fixEnderDragonSpawnAngles(WrapperPlayServerSpawnEntity w) {
        fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
        w.setHeadYaw(wrapDegrees180(w.getHeadYaw() + 180f));
    }

    static void fixEnderDragonLivingSpawnAngles(WrapperPlayServerSpawnLivingEntity w) {
        fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
        w.setHeadPitch(wrapDegrees180(w.getHeadPitch() + 180f));
    }

    static void fixEnderDragonYawPitch(float yaw, float pitch, Consumer<Float> setYaw, Consumer<Float> setPitch) {
        setYaw.accept(wrapDegrees180(yaw + 180f));
        setPitch.accept(clampPitch(-pitch));
    }

    static float wrapDegrees180(float deg) {
        float r = deg % 360f;
        if (r > 180f) {
            r -= 360f;
        }
        if (r < -180f) {
            r += 360f;
        }
        return r;
    }

    static float clampPitch(float pitch) {
        return Math.max(-90f, Math.min(90f, pitch));
    }
}
