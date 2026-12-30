# Current development configuration

Legacy config.yml keeps weapon names, lore, material, glint, model, cooldowns, shop slots and prices. New ability settings are listed in the bundled config. Missing keys fall back to bundled defaults.

hud.yml controls inventory ordering, inventory sources, timing, ready gradients, separator and countdown format. Countdown uses ceiling rounding. A single player scheduler checks inventory every 5 ticks and refreshes the action bar every 2 ticks by default. Legacy auto remains above the hotbar, even when many weapons are carried; bossbar mode is explicit opt-in. Existing timing settings are preserved. Minecraft offers only a single action-bar line, so narrow clients may clip long lists; competing plugin action bars can overwrite it.

cosmetics.yml contains disabled Frostbound example mappings for each weapon. Enable only after assigning corresponding resource-pack models.

protected-regions accepts maps with world, min-x/max-x, min-y/max-y and min-z/max-z. This is preliminary protection, not a production claim plugin integration. Dash now checks sampled paths and cancels movement during its short dash window. This remains unverified in real region-boundary tests.
