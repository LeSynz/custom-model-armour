# Custom Model Armour

A server-side mod for Minecraft 26.2 that allows custom hat models to appear on helmets when they are worn.
Those players who have the server resource pack will see a normal helmet, whereas all the others will not.

No client install needed.

## Why it's needed

The custom model data applies to all items in the game with the exception of worn armour. Armour obtains its appearance
from the `equippable` component's `asset_id`, and unlike item models there's no fallback - point it
You have something that no one else in your pack has and those players who don't have the pack see nothing whatever - invisible armour.

It's impossible to express 'my model, if you have it, otherwise vanilla' in the data format. That's the
gap this fills.

## How it works

The helmet is stored just like a regular netherite helmet, with only the `custom_model_data` included.
That appears to be correct for everybody without any intervention from a moderator. The moderator then upgrades it.
Since it knows that the players have loaded the pack, it sends out the packets so that the client will then display the hat.

The same item is listed on the server but has two descriptions transmitted over the wire.

It has been deliberately designed in this way. When the mod is switched off or if it causes crashes, or if it can't determine whether someone has
Everyone in the pack just sees ordinary armour - nothing is able to float or turn invisible.

## Setup

Put the jar into the mods/ folder together with Fabric API.
2. In the server.properties file point the resource-pack= option to your pack so that players are offered it.
3. Place a copy of that identical pack in a location that the server can access, and set the option named 'resourcePack' in the configuration file.
   to match.

Step 3 matters: the mod and the players need to be looking at the same pack, or the server and the
Different clients will disagree as to what should be considered a hat.

## Config

`config/custom-model-armour.json`:

```json
{
  "resourcePack": "resourcepack/server-hats.zip",
  "items": ["minecraft:netherite_helmet"],
  "extraCustomModelData": []
}
```

- **resourcePack** - either a `.zip` file or a folder that has been unpacked. Paths used are relative to the server directory.
- **items** - the items that one should upgrade.
- **extraCustomModelData** - additional values in addition to those included in the pack; usually empty and only required if the
  The server is unable to read the pack.

The hat values themselves are read out of the pack's own item definitions, so adding a hat means
Only the pack being edited.

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/cma refresh` | anyone | Resends everyone's gear to you, if pack status landed late |
| `/cma set <n>` | op | Sets `custom_model_data` on the held item, and tells you if it's a known hat |
| `/cma reload` | op | Re-reads the config and the pack |

refresh is intentionally available to players since it serves as a solution in the case where someone can only see plain helmets.

## Things to know

- Mixins attach themselves to the internal Minecraft classes, so each time Minecraft is updated you should check them.
- The head slot is the only one that is dealt with; the chestplates, boots and elytra would function in the same way, but aren't
  wired up yet.
- If you want to add a hat to the pack, you'll need to carry out a '/cma reload' (or restart) so that the worn models will pick it up.
