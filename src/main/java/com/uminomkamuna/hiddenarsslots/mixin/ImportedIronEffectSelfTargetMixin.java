package com.uminomkamuna.hiddenarsslots.mixin;

import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Ars Self can resolve its imported-effect child with a BlockHitResult.
 * Ars 'n' Spells' SELF target validator only accepts an EntityHitResult
 * whose entity is the caster. Re-dispatch SELF catalog entries with the
 * caster as the hit entity so the existing authorization and Iron bridge
 * receive the target they require.
 */
@Mixin(targets = "com.otectus.arsnspells.glyph.ImportedIronEffect", remap = false)
public abstract class ImportedIronEffectSelfTargetMixin {

    @Inject(method = "onResolveBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void hiddenarsslots$resolveSelfGlyphOnCaster(
            BlockHitResult hit,
            Level world,
            LivingEntity shooter,
            SpellStats stats,
            SpellContext context,
            SpellResolver resolver,
            CallbackInfo ci) {
        try {
            Class<?> effectClass = Class.forName("com.otectus.arsnspells.glyph.ImportedIronEffect");
            Object entry = effectClass.getMethod("entry").invoke(this);
            Object target = entry.getClass().getMethod("target").invoke(entry);
            if (!"SELF".equals(String.valueOf(target))) {
                return;
            }

            Class<?> runtimeClass = Class.forName("com.otectus.arsnspells.glyph.runtime.GlyphRuntime");
            Method resolve = runtimeClass.getMethod(
                    "resolve",
                    effectClass,
                    HitResult.class,
                    Level.class,
                    LivingEntity.class,
                    SpellStats.class,
                    SpellContext.class,
                    SpellResolver.class);
            resolve.invoke(null, this, new EntityHitResult(shooter), world, shooter, stats, context, resolver);
            ci.cancel();
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("Ars self-target glyph dispatch failed", cause);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not dispatch Ars self-target imported glyph", ex);
        }
    }
}
