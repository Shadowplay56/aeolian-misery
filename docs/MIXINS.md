# Mixins

Only where NeoForge has no hook. All are in `dev.aeolian.mixin`. None replaces a whole method.

| Mixin | What it does | Why there is no other way |
|---|---|---|
| `LevelMixin` | `Level.precipitationAt` answers by season | The game asks the biome, whose temperature never changes. Everything that wants to know whether it rains or snows somewhere goes through this method. |
| `FireBlockMixin` | Fire runs over dry grass and doesn't take hold of wet wood | No event asks whether a block may burn or where a fire spreads to. |
| `CraftingMenuMixin` | Planks from wet logs are wet | The event after crafting comes too late: the slot would show dry planks, and shift-clicking would give them. |
| `LivingEntityMixin` | A mob that has passed out in bad air does nothing | The game's own switch, `NoAI`, also stops falling and being pulled, and is saved with the mob. Goals can be blocked by events, but villagers and goats don't use them. |
| `ServerLevelMixin` | `ServerLevel.tickPrecipitation` places no snow and ice of its own while the snow module is on, and fills cauldrons by season | It only knows the biome and one layer of snow. The game rule for the depth of snow stops snow, but not ice. |
| `WeatherEffectRendererMixin` (client) | Draws rain or snow by season | The renderer asks the biome directly. |
| `CampfireSmokeParticleMixin` (client) | Smoke of campfires, charcoal stacks and wind furnaces leans with the wind | Particles have no event, and the smoke of the game's own campfires has to lean too. |
| `SpreadingSnowyBlockMixin` | Grass survives below more than one layer of snow | The game turns it to dirt. After one winter no meadow would be left. |
| `PlayerChunkSenderMixin` | Land that is not up to date yet is sent later | The events around sending a chunk can't be cancelled. What is left out stays in the game's own queue. |
| `FoodDataAccessor` | Reads a player's exhaustion | A blizzard doubles what the player uses up, and the game has no getter for it. |
| `AbstractFurnaceBlockEntityMixin` | A furnace without bellows beside it doesn't smelt iron | No event asks what a furnace may smelt, and recipes don't know where the furnace stands. |
| `FoodDataMixin` | No natural healing while a player is frozen, has no water left or suffocates in bad air. In Misery none at all, and food gives less | The only hook, `LivingHealEvent`, doesn't tell natural healing from a potion. |
| `BaseTorchBlockMixin` | A torch burns down when its time comes | Torches ignore the ticks that are scheduled for them, and no event tells about those. |
| `CreeperAccessor` | Sets how long a creeper hisses | The number is private, and the game only reads it from a saved creeper. |
| `LightmapRenderStateExtractorMixin` (client) | Nights and caves are really dark | The events for fog and sky don't reach the light on blocks, and the brightness slider works against them. |
