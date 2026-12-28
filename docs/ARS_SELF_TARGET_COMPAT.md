# Ars imported self-target compatibility patch

This build adds a server-side Mixin for Ars 'n' Spells' ImportedIronEffect.

When Ars dispatches an imported glyph through onResolveBlock, catalog entries whose target kind is SELF are re-dispatched through the existing GlyphRuntime.resolve path with an EntityHitResult for the caster. This satisfies Ars 'n' Spells' existing SELF-target authorization and preserves its normal payment, cooldown, native pre-cast, and effect execution pipeline.

The patch is deliberately limited to catalog entries whose declared target is SELF. Non-SELF imported glyphs retain their original block-hit behavior.

Build validation is required before distributing the JAR.
