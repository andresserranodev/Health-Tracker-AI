package com.puzzlebench.healthtracker.domain

/** Which extractor reads the photo. [Auto] tries them in order: Gemini Nano, Gemma, OCR. */
enum class ExtractionStrategy { Auto, GeminiNano, Gemma, Ocr }
