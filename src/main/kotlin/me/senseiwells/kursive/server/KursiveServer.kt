package me.senseiwells.kursive.server

import com.mojang.brigadier.suggestion.SuggestionProvider
import me.senseiwells.kursive.common.Kursive
import me.senseiwells.kursive.common.Kursive.CommonCommandHandler
import me.senseiwells.kursive.common.permissions.KursivePermissions
import me.senseiwells.kursive.common.script.definition.resolver.PolledFileScriptDefinitionSource
import me.senseiwells.kursive.common.script.execution.ExecutionEnvironment
import me.senseiwells.kursive.common.script.instance.ScriptInstances
import me.senseiwells.kursive.common.utils.ScriptFileUtils
import me.senseiwells.kursive.common.utils.checkPermission
import me.senseiwells.kursive.server.config.KursiveServerConfig
import me.senseiwells.kursive.server.script.ServerExecutionEnvironment
import me.senseiwells.kursive.server.sync.ServerRemoteScriptsManager
import net.casual.arcade.commands.utils.registerLiteral
import net.casual.arcade.commands.utils.requiresContext
import net.casual.arcade.events.GlobalEventHandler
import net.casual.arcade.events.server.ServerStartEvent
import net.casual.arcade.events.server.ServerStopEvent
import net.casual.arcade.events.server.ServerTickEvent
import net.casual.arcade.events.utils.register
import net.casual.arcade.utils.coroutine.launch
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.storage.LevelResource
import java.nio.file.Path

object KursiveServer: ModInitializer, CommonCommandHandler<MinecraftServer, CommandSourceStack> {
    override lateinit var scripts: ScriptInstances<MinecraftServer>

    val config = KursiveServerConfig.read()

    override fun onInitialize() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.registerLiteral("kursive-server") {
                requiresContext { context -> context.checkPermission(KursivePermissions.RUN_REMOTE_SCRIPTS) }
                Kursive.registerCommonCommands(this, KursiveServer)
            }
        }

        GlobalEventHandler.Server.register<ServerStartEvent>(::onServerStart)
        GlobalEventHandler.Server.register<ServerTickEvent>(::onServerTick)
        GlobalEventHandler.Server.register<ServerStopEvent>(::onServerStop)

        ServerRemoteScriptsManager.registerEvents()
    }

    override fun environment(minecraft: MinecraftServer, args: List<String>): ExecutionEnvironment<MinecraftServer, *> {
        return ServerExecutionEnvironment(minecraft, args)
    }

    override fun failure(source: CommandSourceStack, component: Component) {
        source.sendFailure(component)
    }

    override fun success(source: CommandSourceStack, component: Component) {
        source.sendSuccess({ component }, false)
    }

    override fun minecraft(source: CommandSourceStack): MinecraftServer {
        return source.server
    }

    override fun scriptSuggestions(): SuggestionProvider<CommandSourceStack> {
        return SuggestionProviders.serverOnly { _, _, builder -> this.scripts.suggestions(builder) }
    }

    fun directory(server: MinecraftServer): Path {
        return server.getWorldPath(LevelResource.ROOT).resolve(Kursive.MOD_ID)
    }

    fun scriptsDirectory(server: MinecraftServer): Path {
        return this.directory(server).resolve(ScriptFileUtils.SCRIPTS_DIRECTORY)
    }

    private fun onServerStart(event: ServerStartEvent) {
        val server = event.server
        this.scripts = ScriptInstances(
            PolledFileScriptDefinitionSource(this.scriptsDirectory(server))
        ) { script -> ServerRemoteScriptsManager.synchronize(server, script) }

        this.scripts.initialize(true)
        server.launch {
            scripts.start(environment(server))
        }
    }

    private fun onServerTick(@Suppress("Unused") event: ServerTickEvent) {
        this.scripts.update()
    }

    private fun onServerStop(@Suppress("Unused") event: ServerStopEvent) {
        this.scripts.close()
    }
}