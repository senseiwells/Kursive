package me.senseiwells.kursive.common.script.configuration

import me.senseiwells.kursive.annotation.KursiveScript
import me.senseiwells.kursive.common.utils.ScriptConfigurationUtils
import kotlin.script.experimental.api.*
import kotlin.script.experimental.dependencies.CompoundDependenciesResolver
import kotlin.script.experimental.dependencies.DependsOn
import kotlin.script.experimental.dependencies.FileSystemDependenciesResolver
import kotlin.script.experimental.dependencies.Repository
import kotlin.script.experimental.dependencies.maven.MavenDependenciesResolver
import kotlin.script.experimental.dependencies.resolveFromScriptSourceAnnotations
import kotlin.script.experimental.jvm.JvmDependency
import kotlin.script.experimental.jvm.dependenciesFromCurrentContext
import kotlin.script.experimental.jvm.jvm
import kotlin.script.experimental.jvm.jvmTarget
import kotlin.script.experimental.util.filterByAnnotationType
import kotlinx.coroutines.runBlocking

open class BaseScript

object ScriptWithClasspathCompilationConfiguration: ScriptCompilationConfiguration({
    defaultImports(DependsOn::class, Repository::class, KursiveScript::class)
    jvm {
        jvmTarget("25")
        dependenciesFromCurrentContext(wholeClasspath = true)
    }
    refineConfiguration {
        onAnnotations(KursiveScript::class, handler = ::configureScript)
        onAnnotations(DependsOn::class, Repository::class, handler = ::configureMavenDependencies)
    }
    // We need this so that everything is loaded with the KnotClassLoader
    hostConfiguration(ScriptConfigurationUtils.HOST_CONFIGURATION)
    baseClass(BaseScript::class)
}) {
    private fun readResolve(): Any = ScriptWithClasspathCompilationConfiguration
}

private val dependencyResolver = CompoundDependenciesResolver(
    FileSystemDependenciesResolver(),
    MavenDependenciesResolver()
)

private fun configureMavenDependencies(
    context: ScriptConfigurationRefinementContext
): ResultWithDiagnostics<ScriptCompilationConfiguration> {
    val annotations = context.collectedData?.get(ScriptCollectedData.collectedAnnotations)
        ?.filter { (annotation, _) -> annotation is DependsOn || annotation is Repository }
        ?.takeIf { it.isNotEmpty() }
        ?: return context.compilationConfiguration.asSuccess()
    return runBlocking {
        dependencyResolver.resolveFromScriptSourceAnnotations(annotations)
    }.onSuccess { classpath ->
        context.compilationConfiguration.with {
            dependencies.append(JvmDependency(classpath))
        }.asSuccess()
    }
}

private fun configureScript(
    context: ScriptConfigurationRefinementContext
): ResultWithDiagnostics<ScriptCompilationConfiguration> {
    val (annotation) = context.collectedData?.get(ScriptCollectedData.collectedAnnotations)
        ?.filterByAnnotationType<KursiveScript>()
        ?.firstOrNull()
        ?: return context.compilationConfiguration.asSuccess()
    val metadata = ScriptMetadata.parse(annotation)
        .onFailure { return ResultWithDiagnostics.Failure(it.reports) }
        .valueOrThrow()
    return context.compilationConfiguration.with {
        scriptMetadata(metadata)
    }.asSuccess()
}