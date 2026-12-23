package com.puzzlebench.healthtracker.domain

import com.google.mlkit.genai.schema.annotations.Generable
import com.google.mlkit.genai.schema.annotations.Guide

/** Structured Output target: the three values read from the monitor display. */
@Generable
data class ExtractedVitals(
    @Guide(description = "Systolic blood pressure in mmHg (SYS), the top number", minimum = 60.0, maximum = 260.0)
    val sys: Int,

    @Guide(description = "Diastolic blood pressure in mmHg (DIA), the bottom number", minimum = 30.0, maximum = 150.0)
    val dia: Int,

    @Guide(description = "Pulse rate in beats per minute (PPM)", minimum = 30.0, maximum = 220.0)
    val ppm: Int,
)
