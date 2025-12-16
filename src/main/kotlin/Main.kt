package brightspark

import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Point
import java.awt.image.BufferedImage
import java.awt.image.WritableRaster
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.math.round
import kotlin.time.Duration.Companion.seconds

val silhouetteColour = intArrayOf(0, 102, 153)
val dropShadowColour = intArrayOf(0, 0, 0)
const val dropShadowAlphaMult = 0.75F
val dexRange = (1..1025)

suspend fun main() {
	val outputPath = Path("output")
	val whoPath = outputPath.resolve("who").createDirectories()
	val thatPath = outputPath.resolve("that").createDirectories()
	val bgImage = withContext(Dispatchers.IO) {
		ImageIO.read(Path("src/main/resources/bg.png").toFile())
	}

	val http = HttpClient(CIO)
	val jobs = withContext(Dispatchers.Default) {
		dexRange.map { dexNum ->
			launch {
				createsImageForPokemon(http, dexNum, bgImage, whoPath, thatPath)
			}
		}
	}
	jobs.joinAll()
	println("Done!")
}

fun url(dexNum: Int): String =
	"https://raw.githubusercontent.com/PokeAPI/sprites/refs/heads/master/sprites/pokemon/other/home/$dexNum.png"

suspend fun createsImageForPokemon(
	http: HttpClient,
	dexNum: Int,
	bgImage: BufferedImage,
	whoPath: Path,
	thatPath: Path
) {
	println("Creating $dexNum...")
	val response = http.get(url(dexNum)) {
		timeout { connectTimeoutMillis = 60.seconds.inWholeMilliseconds }
	}
	if (response.status.isSuccess()) {
		val image = response.bodyAsBytes().inputStream().use { ImageIO.read(it) }
		createWhoImage(dexNum, image, bgImage, whoPath)
		createThatImage(dexNum, image, bgImage, thatPath)
	} else {
		error("Failed to create $dexNum")
	}
}

suspend fun createWhoImage(dexNum: Int, pokeImage: BufferedImage, bgImage: BufferedImage, outputPath: Path) {
	val silhouetteImage = createPokeSilhouette(pokeImage, silhouetteColour)
	val finalImage = writePokeImageOntoBg(silhouetteImage, bgImage)
	println("Created who $dexNum, writing to file...")
	writeImageToFile("$dexNum", finalImage, outputPath)
}

suspend fun createThatImage(dexNum: Int, pokeImage: BufferedImage, bgImage: BufferedImage, outputPath: Path) {
	val finalImage = writePokeImageOntoBg(pokeImage, bgImage)
	println("Created that $dexNum, writing to file...")
	writeImageToFile("$dexNum", finalImage, outputPath)
}

fun writePokeImageOntoBg(pokeImage: BufferedImage, bgImage: BufferedImage): BufferedImage =
	BufferedImage(bgImage.width, bgImage.height, BufferedImage.TYPE_INT_ARGB).apply {
		createGraphics().apply {
			drawImage(bgImage, 0, 0, null)
			val dropShadow = createPokeSilhouette(pokeImage, dropShadowColour, dropShadowAlphaMult)
			drawImage(dropShadow, -2, 12, 256, 256, null)
			drawImage(pokeImage, 4, 4, 256, 256, null)
			dispose()
		}
	}

fun createPokeSilhouette(pokeImage: BufferedImage, rbgColour: IntArray, alphaMult: Float? = null): BufferedImage {
	val image = BufferedImage(pokeImage.width, pokeImage.height, BufferedImage.TYPE_INT_ARGB)
	val newData = WritableRaster.createWritableRaster(pokeImage.sampleModel, pokeImage.data.dataBuffer, Point(0, 0))
	(0 until newData.width).forEach { x ->
		(0 until newData.height).forEach { y ->
			val pixel = newData.getPixel(x, y, IntArray(4))
			var alpha = pixel[3]
			alphaMult?.run { alpha = round(alpha.toFloat() * this).toInt() }
			newData.setPixel(x, y, rbgColour + alpha)
		}
	}
	image.data = newData
	return image
}

suspend fun writeImageToFile(fileName: String, image: BufferedImage, path: Path) {
	withContext(Dispatchers.IO) {
		ImageIO.write(image, "png", path.resolve("$fileName.png").toFile())
		println("Written $fileName.png to file")
	}
}
