package com.arkhins.nihonjo.core.stroke_evaluator

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import com.arkhins.nihonjo.core.PathApproximation
import com.arkhins.nihonjo.core.approximateEvenly
import com.arkhins.nihonjo.core.center
import com.arkhins.nihonjo.core.decreaseAll
import com.arkhins.nihonjo.core.euclDistance
import com.arkhins.nihonjo.core.logger.Logger
import com.arkhins.nihonjo.core.relativeScale
import com.arkhins.nihonjo.core.scaled
import com.arkhins.nihonjo.presentation.common.ui.kanji.KanjiSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class DefaultKanjiStrokeEvaluator : KanjiStrokeEvaluator {

    companion object {
        private const val SIMILARITY_ERROR_THRESHOLD = 100f
        private const val INTERPOLATION_POINTS = 22
        // In the 109-unit kanji box: a straight line is about a unit thick however it's drawn.
        // Higher lets a long stroke through with the wrong shape (a V for 一).
        private const val MIN_SCALE_DIMENSION = 1f
    }

    override fun areStrokesSimilar(
        first: Path, second: Path
    ): Boolean {
        val error = getError(first, second)
        return error <= SIMILARITY_ERROR_THRESHOLD
    }

    private fun getError(first: Path, second: Path): Float {
        val firstApproximation = first
            .approximateEvenly(INTERPOLATION_POINTS) as? PathApproximation.Success

        if (firstApproximation == null) {
            Logger.d("Couldn't approximate first path")
            return SIMILARITY_ERROR_THRESHOLD + 1
        }

        val secondApproximation = second
            .approximateEvenly(INTERPOLATION_POINTS) as? PathApproximation.Success

        if (secondApproximation == null) {
            Logger.d("Couldn't approximate second path")
            return SIMILARITY_ERROR_THRESHOLD + 1
        }

        val lengthDiff = abs(firstApproximation.length - secondApproximation.length)
        val lengthDifferenceError = 20f * lengthDiff / KanjiSize

        val firstCenter = firstApproximation.points.center()
        val secondCenter = secondApproximation.points.center()

        val centerDifferenceError = 2f * euclDistance(firstCenter, secondCenter)

        val centeredFirstPoints = firstApproximation.points.decreaseAll(firstCenter)
        val centeredSecondPoints = secondApproximation.points.decreaseAll(secondCenter)

        val (rawFirstScale, rawSecondScale) = relativeScale(centeredFirstPoints, centeredSecondPoints)
        // The same floor for the scaling below: a stroke drawn perfectly straight has no width (or
        // height), and dividing by it gave an infinite error, so a dot written as a tick never passed.
        val firstScale = rawFirstScale.withMinSide(MIN_SCALE_DIMENSION)
        val secondScale = rawSecondScale.withMinSide(MIN_SCALE_DIMENSION)
        val relativeScaleError = getScaleError(firstScale, secondScale)

        val firstScaledToSecond = centeredFirstPoints.scaled(
            scaleX = secondScale.width / firstScale.width,
            scaleY = secondScale.height / firstScale.height
        )

        val pointsDistanceSum = firstScaledToSecond.zip(centeredSecondPoints)
            .sumOf { euclDistance(it.first, it.second).toDouble() }.toFloat()
        val pointsDistanceError = .2f * pointsDistanceSum

        val cumulativeError =
            lengthDifferenceError + centerDifferenceError + relativeScaleError + pointsDistanceError
        Logger.d("error[$cumulativeError] lengthErr[$lengthDifferenceError] centerDiffErr[$centerDifferenceError] scaleErr[$relativeScaleError] distanceErr[$pointsDistanceError]")
        return cumulativeError
    }

    private fun getScaleError(firstScale: Size, secondScale: Size): Float {
        val widthScaleDiff = bigSideToShortSideRatio(firstScale.width, secondScale.width)
        val heightScaleDiff = bigSideToShortSideRatio(firstScale.height, secondScale.height)

        return 5f * (widthScaleDiff + heightScaleDiff)
    }

    private fun Size.withMinSide(minSideValue: Float) = Size(
        max(minSideValue, width),
        max(minSideValue, height)
    )

    private fun bigSideToShortSideRatio(side1: Float, side2: Float): Float {
        return max(side1, side2) / min(side1, side2)
    }

}