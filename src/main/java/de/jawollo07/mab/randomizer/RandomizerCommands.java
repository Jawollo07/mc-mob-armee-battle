package de.jawollo07.mab.randomizer;

import org.bukkit.inventory.ItemStack;

import com.mojang.brigadier.Command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import de.jawollo07.mab.MobArmeeBattle;
import de.jawollo07.mab.randomizer.ForbiddenItems;

public class RandomizerCommands {

    private static ForbiddenItems forbiddenItems;
    private final MobArmeeBattle plugin;

    public RandomizerCommands(MobArmeeBattle plugin) {
        this.plugin = plugin;
        this.forbiddenItems = new ForbiddenItems(plugin);
    }

    public static LiteralArgumentBuilder<CommandSourceStack> getCommandBranch() {
        return Commands.literal("randomizer")
                .requires(source -> source.getSender().hasPermission(""))
                .executes(ctx -> {
                    ctx.getSource().getSender().sendRichMessage("");
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("fi")
                        .then(Commands.literal("add")
                                .then(Commands.argument("item", ArgumentTypes.itemStack())
                                        .executes(ctx -> {
                                            ItemStack item = ctx.getArgument("item", ItemStack.class);
                                            String itemName = item.getType().name();

                                        }))));
    }
}
