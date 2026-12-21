package de.jawollo07.mab;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.jawollo07.mab.randomizer.RandomizerCommands;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;

public class CommandManager {

    private final MobArmeeBattle plugin;

    public CommandManager(MobArmeeBattle mobArmeeBattle) {
        this.plugin = mobArmeeBattle;
    }

    public void createCommands(String rootName, String... aliases) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(rootName);

        RandomizerCommands rCommands = new RandomizerCommands();
        root.then(rCommands.getCommandBranch());

        this.plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, commands -> {
            commands.registrar().register(
                    root.build(),
                    "Hauptbefehl für MobArmeeBattle",
                    List.of(aliases));
        });
    }
}