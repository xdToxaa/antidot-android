package com.example.pauseapp.ui

val ReflectionPrompts = listOf(
    "Тебе правда сейчас нужно это приложение?",
    "Стоит ли это следующих 15 минут твоего времени?",
    "Почувствуешь ли ты себя лучше через 10 минут скроллинга?",
    "Тебе правда нужно зайти сюда прямо сейчас?",
    "Это действительно поможет тебе сейчас отдохнуть?",
    "Ты правда открыл это с конкретной целью?",
    "Вспомнишь ли ты через час, что вообще тут смотрел?",
    "Это сейчас важнее твоих дел?",
)

fun randomReflectionPrompt(previous: String? = null): String {
    val candidates = if (previous != null && ReflectionPrompts.size > 1) {
        ReflectionPrompts.filter { it != previous }
    } else {
        ReflectionPrompts
    }
    return candidates.random()
}

fun formatAttemptsLast24Hours(appName: String, count: Int): String {
    val safeCount = count.coerceAtLeast(1)
    val mod100 = safeCount % 100
    val mod10 = safeCount % 10
    val timesWord = if (mod10 in 2..4 && mod100 !in 12..14) "раза" else "раз"
    return "Ты пытался открыть $appName $safeCount\u00A0$timesWord за\u00A0последние 24\u00A0часа"
}
