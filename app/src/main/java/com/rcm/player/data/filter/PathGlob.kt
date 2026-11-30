package com.rcm.player.data.filter

/** `**` atravessa diretórios quando ocupa um segmento inteiro. */
internal class PathGlob(pattern: String) {
    private val segments = pattern.split('/')

    fun matches(path: List<String>): Boolean {
        var previous = BooleanArray(path.size + 1)
        previous[0] = true
        for (segment in segments) {
            val current = BooleanArray(path.size + 1)
            if (segment == "**") {
                current[0] = previous[0]
                for (index in path.indices) {
                    current[index + 1] = previous[index + 1] || current[index]
                }
            } else {
                for (index in path.indices) {
                    current[index + 1] = previous[index] && matchesSegment(segment, path[index])
                }
            }
            if (current.none { it }) return false
            previous = current
        }
        return previous.last()
    }

    private fun matchesSegment(pattern: String, name: String): Boolean {
        if ('*' !in pattern && '?' !in pattern) return pattern == name
        var patternIndex = 0
        var nameIndex = 0
        var afterStar = -1
        var starEnd = 0
        while (nameIndex < name.length) {
            val patternPoint = if (patternIndex < pattern.length) pattern.codePointAt(patternIndex) else -1
            val namePoint = name.codePointAt(nameIndex)
            when {
                patternPoint == '*'.code -> {
                    patternIndex++
                    afterStar = patternIndex
                    starEnd = nameIndex
                }
                patternPoint == '?'.code || patternPoint == namePoint -> {
                    patternIndex += Character.charCount(patternPoint)
                    nameIndex += Character.charCount(namePoint)
                }
                afterStar >= 0 -> {
                    starEnd += Character.charCount(name.codePointAt(starEnd))
                    patternIndex = afterStar
                    nameIndex = starEnd
                }
                else -> return false
            }
        }
        while (patternIndex < pattern.length && pattern[patternIndex] == '*') patternIndex++
        return patternIndex == pattern.length
    }
}
