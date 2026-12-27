# Hidden Ars Slot Selector

Client-side helper for Minecraft 1.21.1 NeoForge. It sends the normal Iron's Spellbooks Inscription Table selection packet for slot indices beyond the GUI's 15 visible entries.

## Controls
- `] `: next spellbook slot
- `[ `: previous spellbook slot

Open the Iron's Spellbooks Inscription Table with the target spellbook inserted. Cycle to a slot; if the normal output slot displays a scroll, take it normally. The server-side Inscription Table performs the extraction, so this helper does not directly edit book NBT.

Build: GitHub Actions produces the JAR as the `hidden-ars-slot-selector` workflow artifact.
