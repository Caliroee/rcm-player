package com.rcm.player.benchmark

import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File
import java.util.regex.Pattern
import org.junit.Assume.assumeTrue

internal const val TargetPackage = "com.rcm.player"
internal const val BenchmarkPackage = "com.rcm.player.benchmarktarget"
private const val DeviceWaitMs = 30_000L
private const val CatalogWaitMs = 60_000L
private val FirstFixture = By.text(Pattern.compile("RCM_BENCH_00001\\.(mp4|webm)"))

internal fun fixtureLibrarySize(): Int? {
    val value = InstrumentationRegistry.getArguments().getString("rcmBenchmarkLibrarySize")
        ?: return null
    require(value in setOf("5000", "10000")) { "Use rcmBenchmarkLibrarySize=5000 ou 10000." }
    return value.toInt()
}

internal fun MacrobenchmarkScope.openFixtureLibrary(size: Int) {
    val count = By.text(Pattern.compile("$size (v[ií]deos)", Pattern.CASE_INSENSITIVE))
    check(device.wait(Until.hasObject(count), CatalogWaitMs) == true) {
        "Aguarde o catálogo exibir os $size vídeos sintéticos antes do benchmark."
    }
    val folder = checkNotNull(
        device.wait(Until.findObject(By.text("RCM_BENCHMARK_$size")), DeviceWaitMs),
    ) { "Pasta de benchmark ausente na biblioteca. Prepare as amostras e conceda acesso ao RCM Player." }
    folder.click()
    val first = checkNotNull(
        device.wait(Until.findObject(FirstFixture), DeviceWaitMs),
    ) { "A biblioteca sintética ainda não está indexada." }
    val list = device.findObject(By.scrollable(true))
    check(list != null && first.visibleBounds.intersect(list.visibleBounds)) {
        "A lista paginada de vídeos não está visível."
    }
}

internal fun MacrobenchmarkScope.scrollFixtureLibrary() {
    val list: UiObject2 = checkNotNull(device.findObject(By.scrollable(true))) {
        "A lista da biblioteca não está pronta para rolar."
    }
    val bounds = list.visibleBounds
    val start = bounds.top + bounds.height() * 4 / 5
    val end = bounds.top + bounds.height() / 4
    repeat(5) {
        check(device.swipe(bounds.centerX(), start, bounds.centerX(), end, 18))
        Thread.sleep(350)
    }
    check(!device.hasObject(FirstFixture)) {
        "A rolagem não avançou na biblioteca sintética."
    }
}

internal fun fixturePlaybackIntent(targetPackage: String): Intent {
    val format = InstrumentationRegistry.getArguments().getString("rcmBenchmarkVideo")
    assumeTrue(
        "Prepare o vídeo sintético com benchmark/prepare-library.ps1.",
        format == "mp4" || format == "webm",
    )
    val file = File(Environment.getExternalStorageDirectory(), "Movies/_teste_player/RCM_BENCH_PLAY.$format")
    return Intent(Intent.ACTION_VIEW)
        .setClassName(targetPackage, "$TargetPackage.player.PlayerActivity")
        .setDataAndType(Uri.fromFile(file), "video/$format")
}
