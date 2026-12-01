package com.rcm.player.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingGfxInfoMetric
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.traceprocessor.TraceProcessor
import androidx.test.filters.SdkSuppress
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalMetricApi::class)
class PlayerBenchmarks {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test
    fun startupWithoutCompilation() = startup(CompilationMode.None())

    @Test
    fun startupWithBaselineProfile() = startup(
        CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require),
    )

    @Test
    fun scrollFiveThousandVideos() = scroll(5_000)

    @Test
    fun scrollTenThousandVideos() = scroll(10_000, iterations = 1)

    @SdkSuppress(minSdkVersion = 29)
    @Test
    fun firstVideoFrame() {
        val intent = fixturePlaybackIntent(BenchmarkPackage)
        benchmark.measureRepeated(
            packageName = BenchmarkPackage,
            metrics = listOf(FirstVideoFrameMetric()),
            compilationMode = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.UseIfAvailable),
            startupMode = StartupMode.COLD,
            iterations = Iterations,
            setupBlock = { pressHome() },
        ) {
            startActivityAndWait(intent)
            // Inclui o callback do SurfaceView no trace, mesmo em dispositivos mais lentos.
            Thread.sleep(3_000)
        }
    }

    private fun startup(compilation: CompilationMode) = benchmark.measureRepeated(
        packageName = BenchmarkPackage,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation,
        startupMode = StartupMode.COLD,
        iterations = Iterations,
        setupBlock = { pressHome() },
    ) {
        startActivityAndWait()
    }

    private fun scroll(size: Int, iterations: Int = Iterations) {
        assumeTrue("Prepare a biblioteca sintética de $size vídeos.", fixtureLibrarySize() == size)
        benchmark.measureRepeated(
            packageName = BenchmarkPackage,
            metrics = listOf(FrameTimingMetric(), FrameTimingGfxInfoMetric()),
            compilationMode = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.UseIfAvailable),
            iterations = iterations,
            setupBlock = {
                killProcess()
                startActivityAndWait()
                openFixtureLibrary(size)
            },
        ) {
            scrollFixtureLibrary()
        }
    }

    private companion object {
        const val Iterations = 8
    }
}

@OptIn(ExperimentalMetricApi::class)
private class FirstVideoFrameMetric : TraceMetric() {
    override fun getMeasurements(
        captureInfo: CaptureInfo,
        traceSession: TraceProcessor.Session,
    ): List<Measurement> {
        val row = traceSession.query(
            """
            SELECT frame.ts - request.ts AS elapsedNs
            FROM slice AS request
            JOIN slice AS frame ON frame.track_id = request.track_id AND frame.ts >= request.ts
            JOIN thread_track ON request.track_id = thread_track.id
            JOIN thread USING (utid)
            JOIN process USING (upid)
            WHERE process.name = '$BenchmarkPackage'
                AND request.name = 'RCM.playback.request'
                AND frame.name = 'RCM.playback.firstFrame'
            ORDER BY frame.ts ASC, request.ts DESC
            LIMIT 1
            """.trimIndent(),
        ).firstOrNull()
        checkNotNull(row) { "O trace não registrou a renderização do vídeo. Verifique a amostra e o codec." }
        return listOf(Measurement("firstVideoFrameMs", row.long("elapsedNs") / 1_000_000.0))
    }
}
