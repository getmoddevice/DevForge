package com.devforge.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.ui.about.AboutBrandScreen
import com.devforge.app.ui.dashboard.DashboardScreen
import com.devforge.app.ui.dashboard.DashboardViewModel
import com.devforge.app.ui.diagnostics.SelfTestScreen
import com.devforge.app.ui.module1.dnsssl.DnsSslScreen
import com.devforge.app.ui.module1.mockserver.MockServerScreen
import com.devforge.app.ui.module1.ping.LatencyMonitorScreen
import com.devforge.app.ui.module1.rest.RestWsScreen
import com.devforge.app.ui.module1.scanner.NetworkScannerScreen
import com.devforge.app.ui.module1.urlbuilder.UrlBuilderScreen
import com.devforge.app.ui.module2.diff.TextDiffScreen
import com.devforge.app.ui.module2.encoder.EncoderDecoderScreen
import com.devforge.app.ui.module2.jsonfmt.JsonYamlFormatterScreen
import com.devforge.app.ui.module2.jsontocode.JsonToCodeScreen
import com.devforge.app.ui.module2.regex.RegexTesterScreen
import com.devforge.app.ui.module2.sqlite.SqliteInspectorScreen
import com.devforge.app.ui.module3.cryptolab.CryptoLabScreen
import com.devforge.app.ui.module3.generators.GeneratorsScreen
import com.devforge.app.ui.module3.jwt.JwtDebuggerScreen
import com.devforge.app.ui.module3.keygen.KeypairGenScreen
import com.devforge.app.ui.module3.leakscanner.LeakScannerScreen
import com.devforge.app.ui.module3.totp.TotpScreen
import com.devforge.app.ui.module4.apk.ApkAnalyzerScreen
import com.devforge.app.ui.module4.colorwcag.ColorWcagScreen
import com.devforge.app.ui.module4.cron.CronParserScreen
import com.devforge.app.ui.module4.gist.GistSyncScreen
import com.devforge.app.ui.module4.hardware.HardwareProfilerScreen
import com.devforge.app.ui.module4.markdown.MarkdownPreviewScreen
import com.devforge.app.ui.tools.ai.LocalAiCopilotScreen
import com.devforge.app.ui.tools.net.GrpcGraphqlScreen
import com.devforge.app.ui.tools.plugins.PluginHubScreen
import kotlinx.serialization.Serializable

sealed interface DevForgeRoute {
    @Serializable data object Dashboard : DevForgeRoute

    @Serializable data object RestWsClient : DevForgeRoute
    @Serializable data object MockHttpServer : DevForgeRoute
    @Serializable data object DnsSslInspector : DevForgeRoute
    @Serializable data object NetworkPortScanner : DevForgeRoute
    @Serializable data object UrlParserBuilder : DevForgeRoute
    @Serializable data object PingLatencyMonitor : DevForgeRoute
    @Serializable data object GrpcGraphqlLab : DevForgeRoute

    @Serializable data object JsonYamlFormatter : DevForgeRoute
    @Serializable data object JsonToCode : DevForgeRoute
    @Serializable data object RegexTester : DevForgeRoute
    @Serializable data object TextDiffChecker : DevForgeRoute
    @Serializable data object UniversalEncoder : DevForgeRoute
    @Serializable data object SqliteInspector : DevForgeRoute

    @Serializable data object JwtDebugger : DevForgeRoute
    @Serializable data object CryptoHashLab : DevForgeRoute
    @Serializable data object SshRsaKeygen : DevForgeRoute
    @Serializable data object TotpAuthenticator : DevForgeRoute
    @Serializable data object UuidPasswordGen : DevForgeRoute
    @Serializable data object SecretLeakScanner : DevForgeRoute

    @Serializable data object ApkManifestAnalyzer : DevForgeRoute
    @Serializable data object HardwareProfiler : DevForgeRoute
    @Serializable data object CronParser : DevForgeRoute
    @Serializable data object ColorWcagChecker : DevForgeRoute
    @Serializable data object MarkdownPreviewer : DevForgeRoute
    @Serializable data object GithubGistSync : DevForgeRoute
    @Serializable data object LocalAiCopilot : DevForgeRoute
    @Serializable data object PluginHub : DevForgeRoute
    @Serializable data object AboutBrand : DevForgeRoute
    @Serializable data object SelfTestDiagnostics : DevForgeRoute
}

@Composable
fun DevForgeNavHost(
    pendingRecipeUri: String? = null,
    onConsumeRecipeUri: () -> Unit = {}
) {
    val navController = rememberNavController()
    val dashboardViewModel: DashboardViewModel = hiltViewModel()
    val pipeEngine: ToolPipeEngine = dashboardViewModel.toolPipeEngine

    LaunchedEffect(pendingRecipeUri) {
        val uri = pendingRecipeUri ?: return@LaunchedEffect
        dashboardViewModel.importPipeRecipe(uri)
        navController.popBackStack(DevForgeRoute.Dashboard, inclusive = false)
        onConsumeRecipeUri()
    }

    val navigateToTool: (DevToolId) -> Unit = { toolId ->
        navController.navigate(toolId.toRoute())
    }

    val pipeToTool: (DevToolId, PipePayload) -> Unit = { targetTool, payload ->
        pipeEngine.dispatchPipe(targetTool, payload)
        navController.navigate(targetTool.toRoute())
    }

    val popBack: () -> Unit = {
        navController.popBackStack()
    }

    NavHost(
        navController = navController,
        startDestination = DevForgeRoute.Dashboard
    ) {
        composable<DevForgeRoute.Dashboard> {
            DashboardScreen(
                onOpenTool = navigateToTool,
                onPipeToTool = pipeToTool,
                onOpenAbout = { navController.navigate(DevForgeRoute.AboutBrand) },
                onOpenDiagnostics = { navController.navigate(DevForgeRoute.SelfTestDiagnostics) },
                viewModel = dashboardViewModel
            )
        }

        composable<DevForgeRoute.RestWsClient> {
            RestWsScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.MockHttpServer> {
            MockServerScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.DnsSslInspector> {
            DnsSslScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.NetworkPortScanner> {
            NetworkScannerScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.UrlParserBuilder> {
            UrlBuilderScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.PingLatencyMonitor> {
            LatencyMonitorScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.GrpcGraphqlLab> {
            GrpcGraphqlScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }

        composable<DevForgeRoute.JsonYamlFormatter> {
            JsonYamlFormatterScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.JsonToCode> {
            JsonToCodeScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.RegexTester> {
            RegexTesterScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.TextDiffChecker> {
            TextDiffScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.UniversalEncoder> {
            EncoderDecoderScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.SqliteInspector> {
            SqliteInspectorScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }

        composable<DevForgeRoute.JwtDebugger> {
            JwtDebuggerScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.CryptoHashLab> {
            CryptoLabScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.SshRsaKeygen> {
            KeypairGenScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.TotpAuthenticator> {
            TotpScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.UuidPasswordGen> {
            GeneratorsScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.SecretLeakScanner> {
            LeakScannerScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }

        composable<DevForgeRoute.ApkManifestAnalyzer> {
            ApkAnalyzerScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.HardwareProfiler> {
            HardwareProfilerScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.CronParser> {
            CronParserScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.ColorWcagChecker> {
            ColorWcagScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.MarkdownPreviewer> {
            MarkdownPreviewScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.GithubGistSync> {
            GistSyncScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.LocalAiCopilot> {
            LocalAiCopilotScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.PluginHub> {
            PluginHubScreen(onBack = popBack, onPipeToTool = pipeToTool)
        }
        composable<DevForgeRoute.AboutBrand> {
            AboutBrandScreen(
                appName = "DevForge",
                onOpenDiagnostics = { navController.navigate(DevForgeRoute.SelfTestDiagnostics) },
                onBack = popBack
            )
        }
        composable<DevForgeRoute.SelfTestDiagnostics> {
            SelfTestScreen(onBack = popBack)
        }
    }
}

private fun DevToolId.toRoute(): DevForgeRoute = when (this) {
    DevToolId.REST_WS_CLIENT -> DevForgeRoute.RestWsClient
    DevToolId.MOCK_HTTP_SERVER -> DevForgeRoute.MockHttpServer
    DevToolId.DNS_SSL_INSPECTOR -> DevForgeRoute.DnsSslInspector
    DevToolId.NETWORK_PORT_SCANNER -> DevForgeRoute.NetworkPortScanner
    DevToolId.URL_PARSER_BUILDER -> DevForgeRoute.UrlParserBuilder
    DevToolId.PING_LATENCY_MONITOR -> DevForgeRoute.PingLatencyMonitor
    DevToolId.GRPC_GRAPHQL_LAB -> DevForgeRoute.GrpcGraphqlLab
    DevToolId.JSON_YAML_FORMATTER -> DevForgeRoute.JsonYamlFormatter
    DevToolId.JSON_TO_CODE -> DevForgeRoute.JsonToCode
    DevToolId.REGEX_TESTER -> DevForgeRoute.RegexTester
    DevToolId.TEXT_DIFF_CHECKER -> DevForgeRoute.TextDiffChecker
    DevToolId.UNIVERSAL_ENCODER -> DevForgeRoute.UniversalEncoder
    DevToolId.SQLITE_INSPECTOR -> DevForgeRoute.SqliteInspector
    DevToolId.JWT_DEBUGGER -> DevForgeRoute.JwtDebugger
    DevToolId.CRYPTO_HASH_LAB -> DevForgeRoute.CryptoHashLab
    DevToolId.SSH_RSA_KEYGEN -> DevForgeRoute.SshRsaKeygen
    DevToolId.TOTP_AUTHENTICATOR -> DevForgeRoute.TotpAuthenticator
    DevToolId.UUID_PASSWORD_GEN -> DevForgeRoute.UuidPasswordGen
    DevToolId.SECRET_LEAK_SCANNER -> DevForgeRoute.SecretLeakScanner
    DevToolId.APK_MANIFEST_ANALYZER -> DevForgeRoute.ApkManifestAnalyzer
    DevToolId.HARDWARE_PROFILER -> DevForgeRoute.HardwareProfiler
    DevToolId.CRON_PARSER -> DevForgeRoute.CronParser
    DevToolId.COLOR_WCAG_CHECKER -> DevForgeRoute.ColorWcagChecker
    DevToolId.MARKDOWN_PREVIEWER -> DevForgeRoute.MarkdownPreviewer
    DevToolId.GITHUB_GIST_SYNC -> DevForgeRoute.GithubGistSync
    DevToolId.LOCAL_AI_COPILOT -> DevForgeRoute.LocalAiCopilot
    DevToolId.PLUGIN_HUB -> DevForgeRoute.PluginHub
}
