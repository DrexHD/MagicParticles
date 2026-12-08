package me.drex.magic_particles.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import eu.pb4.playerdata.api.PlayerDataApi;
import me.drex.magic_particles.particles.MagicParticle;
import me.drex.magic_particles.particles.ParticleManager;
import me.drex.magic_particles.util.LocalizedMessage;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;

import java.util.Map;
import java.util.function.Predicate;

import static me.drex.magic_particles.MagicParticlesMod.PARTICLE;

public class MagicParticlesCommand {

    private static final Predicate<CommandSourceStack> ROOT_PREDICATE = PermissionPredicates.require(Identifier.fromNamespaceAndPath("magic-particles", "root"), PermissionLevel.GAMEMASTERS);
    public static final SuggestionProvider<CommandSourceStack> SUGGEST_MAGIC_PARTICLES = SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest((() -> ParticleManager.particles().keySet()
        .stream()
        .filter(id -> context.getSource().checkPermission(Identifier.fromNamespaceAndPath("magic-particles", "particle/" + id), true))
        .iterator()), builder));

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> rootNode = dispatcher.register(
            Commands.literal("magic-particles").requires(ROOT_PREDICATE)
                .executes(MagicParticlesCommand::sendList)
                .then(
                    Commands.literal("set")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath("magic-particles", "particle"), PermissionLevel.GAMEMASTERS))
                        .then(
                            Commands.argument("particle", StringArgument.string()).suggests(SUGGEST_MAGIC_PARTICLES)
                                .executes(MagicParticlesCommand::setParticle)
                        )
                ).then(
                    Commands.literal("disable")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath("magic-particles", "disable"), PermissionLevel.GAMEMASTERS))
                        .executes(MagicParticlesCommand::disable)
                ).then(
                    Commands.literal("reload")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath("magic-particles", "reload"), PermissionLevel.GAMEMASTERS))
                        .executes(MagicParticlesCommand::reload)
                )
        );

        dispatcher.register(Commands.literal("mp").executes(MagicParticlesCommand::sendList)
            .requires(ROOT_PREDICATE).redirect(rootNode));
    }

    private static int sendList(CommandContext<CommandSourceStack> ctx) {
        Map<String, MagicParticle> particles = ParticleManager.particles();

        MutableComponent list = ComponentUtils.formatList(
            particles.entrySet(),
            LocalizedMessage.localized("text.magic_particles.overview.list.separator", ctx.getSource()),
            particleEntry -> LocalizedMessage.localized("text.magic_particles.overview.list.element", Map.of(
                "id", Component.literal(particleEntry.getKey()),
                "name", Component.literal(particleEntry.getValue().name())
            ), ctx.getSource())
        );

        ctx.getSource().sendSuccess(() -> LocalizedMessage.localized("text.magic_particles.overview", Map.of(
            "count", Component.literal(String.valueOf(particles.size())),
            "list", list
        ), ctx.getSource()), false);
        return particles.size();
    }


    private static int reload(CommandContext<CommandSourceStack> ctx) {
        if (ParticleManager.load()) {
            Map<String, MagicParticle> particles = ParticleManager.particles();
            ctx.getSource().sendSuccess(() -> LocalizedMessage.localized("text.magic_particles.reload", ctx.getSource()), false);
            return particles.size();
        } else {
            ctx.getSource().sendFailure(LocalizedMessage.localized("text.magic_particles.error", ctx.getSource()));
        }
        return 1;
    }

    private static int setParticle(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String particle = StringArgument.getString(ctx, "particle");
        if (!ParticleManager.particles().containsKey(particle)) {
            ctx.getSource().sendFailure(LocalizedMessage.localized("text.magic_particles.unknown", ctx.getSource()));
            return 0;
        }
        String name = ParticleManager.particles().get(particle).name();
        if (!ctx.getSource().checkPermission(Identifier.fromNamespaceAndPath("magic-particles", "particle/" + particle), true)) {
            ctx.getSource().sendFailure(LocalizedMessage.localized("text.magic_particles.missing_permission", Map.of(
                "id", Component.literal(particle),
                "name", Component.literal(name)
            ), ctx.getSource()));
            return 0;
        }
        PlayerDataApi.setGlobalDataFor(ctx.getSource().getPlayerOrException(), PARTICLE, StringTag.valueOf(particle));
        ctx.getSource().sendSuccess(() -> LocalizedMessage.localized("text.magic_particles.set", Map.of(
            "id", Component.literal(particle),
            "name", Component.literal(name)
        ), ctx.getSource()), false);
        return 1;
    }

    private static int disable(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        PlayerDataApi.setGlobalDataFor(ctx.getSource().getPlayerOrException(), PARTICLE, null);
        ctx.getSource().sendSuccess(() -> LocalizedMessage.localized("text.magic_particles.unset", ctx.getSource()), false);
        return 1;
    }
}
