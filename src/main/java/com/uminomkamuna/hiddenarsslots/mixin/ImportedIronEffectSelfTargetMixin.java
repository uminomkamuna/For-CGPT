package com.uminomkamuna.hiddenarsslots.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Ars Self may dispatch an imported effect through onResolveBlock. Ars 'n' Spells'
 * SELF authorization requires an EntityHitResult containing the caster. Re-dispatch
 * only catalog entries whose declared target is SELF, using the caster as the hit.
 */
@Mixin(targets = "com.otectus.arsnspells.glyph.ImportedIronEffect", remap = false)
public abstract class ImportedIronEffectSelfTargetMixin {

    @Inject(method = "onResolveBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void hiddenarsslots$resolveSelfGlyphOnCaster(
            BlockHitResult hit,
            @Coerce Object world,
            @Coerce Object shooter,
            @Coerce Object stats,
            @Coerce Object context,
            @Coerce Object resolver,
            CallbackInfo ci) {
        try {
            ClassLoader loader = this.getClass().getClassLoader();
            Class<?> effectClass = Class.forName("com.otectus.arsnspells.glyph.ImportedIronEffect", true, loader);
            Object entry = effectClass.getMethod("entry").invoke(this);
            Object target = entry.getClass().getMethod("target").invoke(entry);
            if (!"SELF".equals(String.valueOf(target))) return;

            Class<?> runtimeClass = Class.forName("com.otectus.arsnspells.glyph.runtime.GlyphRuntime", true, loader);
            Method resolve = runtimeClass.getMethod(
                    "resolve",
                    effectClass,
                    HitResult.class,
                    Class.forName("net.minecraft.world.level.Level", true, loader),
                    Class.forName("net.minecraft.world.entity.LivingEntity", true, loader),
                    Class.forName("com.hollingsworth.arsnouveau.api.spell.SpellStats", true, loader),
                    Class.forName("com.hollingsworth.arsnouveau.api.spell.SpellContext", true, loader),
                    Class.forName("com.hollingsworth.arsnouveau.api.spell.SpellResolver", true, loader));
            resolve.invoke(null, this, new EntityHitResult((Entity) shooter), world, shooter, stats, context, resolver);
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
