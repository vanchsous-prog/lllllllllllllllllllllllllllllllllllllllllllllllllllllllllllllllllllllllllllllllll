package com.livingbuddy.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

import java.util.List;
import java.util.Random;

public final class LivingBuddyClient implements ClientModInitializer {
    private static final Random RANDOM = new Random();
    private static String message = "Привет! Давай исследовать мир вместе.";
    private static long messageUntil = 0;
    private static long nextBlink = 0;
    private static long blinkUntil = 0;
    private static long nextAmbientThought = 0;
    private static long lastHungerNotice = 0;
    private static long lastThreatNotice = 0;
    private static long lastLookNotice = 0;
    private static long lastItemNotice = 0;
    private static Emotion emotion = Emotion.HAPPY;
    private static String lastLookedAt = "";
    private static int idleTicks = 0;
    private static int lastFood = 20;

    private enum Emotion { HAPPY, CURIOUS, SCARED, TIRED, SURPRISED, NEUTRAL }

    @Override
    public void onInitializeClient() {
        long now = System.currentTimeMillis();
        nextBlink = now + 2500;
        nextAmbientThought = now + 9000;
        ClientTickEvents.END_CLIENT_TICK.register(LivingBuddyClient::tick);
        HudRenderCallback.EVENT.register(LivingBuddyClient::renderHud);
    }

    private static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        long now = System.currentTimeMillis();
        if (now >= nextBlink) {
            blinkUntil = now + 145;
            nextBlink = now + 2200 + RANDOM.nextInt(3600);
        }

        int food = client.player.getHungerManager().getFoodLevel();
        if (food <= 7 && now - lastHungerNotice > 18000) {
            say("Я проголодался... Не против немного перекусить?", Emotion.TIRED, 5500);
            lastHungerNotice = now;
        } else if (food > lastFood && lastFood <= 7) {
            say("О, спасибо! Теперь мне гораздо лучше.", Emotion.HAPPY, 4200);
        }
        lastFood = food;

        List<Entity> nearby = client.world.getOtherEntities(client.player,
                new Box(client.player.getBlockPos()).expand(8), e -> e.isAlive());
        Entity threat = nearby.stream().filter(e -> e instanceof HostileEntity).findFirst().orElse(null);
        if (threat != null && now - lastThreatNotice > 9000) {
            if (threat instanceof CreeperEntity) say("КРИПЕР! Мне совсем не нравится его вид!", Emotion.SCARED, 5000);
            else say("Ой, рядом враждебный моб. Будь осторожен!", Emotion.SCARED, 4800);
            lastThreatNotice = now;
        }

        Entity item = nearby.stream().filter(e -> e instanceof ItemEntity).findFirst().orElse(null);
        if (item != null && now - lastItemNotice > 14000) {
            say("О, смотри! На земле что-то лежит.", Emotion.CURIOUS, 4200);
            lastItemNotice = now;
        }

        HitResult hit = client.crosshairTarget;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            String blockName = client.world.getBlockState(blockHit.getBlockPos()).getBlock().getName().getString();
            if (!blockName.equals(lastLookedAt) && now - lastLookNotice > 10000) {
                lastLookedAt = blockName;
                say("Интересно... Это " + blockName + ".", Emotion.CURIOUS, 3800);
                lastLookNotice = now;
            }
        }

        if (client.player.getVelocity().getX() * client.player.getVelocity().getX() + client.player.getVelocity().getZ() * client.player.getVelocity().getZ() < 0.002) idleTicks++;
        else idleTicks = 0;
        if (idleTicks > 20 * 90 && now - nextAmbientThought > 15000) {
            say("Мы так долго стоим. Может, немного отдохнём?", Emotion.TIRED, 4500);
            idleTicks = 0;
            nextAmbientThought = now + 15000;
        }

        if (now > messageUntil && now > nextAmbientThought) {
            String[] thoughts = {
                    "Как думаешь, что находится за тем холмом?",
                    "Мне нравится рассматривать этот мир.",
                    "Слышал? Кажется, где-то рядом кто-то ходит.",
                    "Интересно, сколько ещё неизведанных мест впереди?",
                    "Я здесь, если захочешь что-нибудь исследовать."
            };
            say(thoughts[RANDOM.nextInt(thoughts.length)], Emotion.NEUTRAL, 4200);
            nextAmbientThought = now + 22000 + RANDOM.nextInt(18000);
        }
    }

    private static void say(String text, Emotion mood, int duration) {
        message = text;
        emotion = mood;
        messageUntil = System.currentTimeMillis() + duration;
    }

    private static void renderHud(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        long now = System.currentTimeMillis();
        int center = client.getWindow().getScaledWidth() / 2;
        int bottom = client.getWindow().getScaledHeight();

        // Compact companion face, placed above the experience bar.
        int faceW = 58, faceH = 30;
        int x = center - faceW / 2;
        int y = bottom - 67;
        context.fill(x, y, x + faceW, y + faceH, 0xCC17202B);
        context.fill(x + 2, y + 2, x + faceW - 2, y + faceH - 2, 0xEE263747);
        boolean blink = now < blinkUntil;
        int eyeY = y + 10;
        int eyeW = blink ? 11 : 8;
        int eyeH = blink ? 2 : 10;
        int leftX = x + 14 + (emotion == Emotion.CURIOUS ? 2 : 0);
        int rightX = x + 36 - (emotion == Emotion.CURIOUS ? 2 : 0);
        int eyeColor = emotion == Emotion.SCARED ? 0xFFFF7777 : emotion == Emotion.TIRED ? 0xFFB7C7D8 : 0xFF9DEBFF;
        context.fill(leftX, eyeY, leftX + eyeW, eyeY + eyeH, eyeColor);
        context.fill(rightX, eyeY, rightX + eyeW, eyeY + eyeH, eyeColor);
        if (!blink && emotion != Emotion.TIRED) {
            context.fill(leftX + 2, eyeY + 2, leftX + 4, eyeY + 5, 0xFFFFFFFF);
            context.fill(rightX + 2, eyeY + 2, rightX + 4, eyeY + 5, 0xFFFFFFFF);
        }
        if (emotion == Emotion.SURPRISED || emotion == Emotion.SCARED) {
            context.fill(x + 27, y + 22, x + 31, y + 25, 0xFFFFD6A0);
        } else if (emotion == Emotion.HAPPY) {
            context.fill(x + 25, y + 22, x + 33, y + 24, 0xFF9DEBFF);
        }

        if (now < messageUntil) {
            Text line = Text.literal(message);
            int textWidth = client.textRenderer.getWidth(line);
            int tx = MathHelper.clamp(center - textWidth / 2, 4, client.getWindow().getScaledWidth() - textWidth - 4);
            int ty = bottom - 86;
            context.fill(tx - 5, ty - 3, tx + textWidth + 5, ty + 13, 0xAA101820);
            context.drawTextWithShadow(client.textRenderer, line, tx, ty, 0xFFFFFFFF);
        }
    }
}
