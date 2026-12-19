package com.pixelfit.app

class Ex(val name: String, val group: String, val pose: Int, val how: String, val tip: String)

val diet = mapOf(
    "Chest & Arms" to "Eat protein within 1-2 hours after training: paneer, eggs, dal, soya chunks, curd, chicken or fish. Add a fruit and plenty of water.",
    "Legs" to "Legs burn lots of energy. Eat carbs plus protein: rice or roti with dal, banana, oats, sprouts. Drink water through the day.",
    "Core" to "Keep meals light and high in fibre: vegetables, salad, fruit, buttermilk. Go easy on fried and sugary food.",
    "Cardio" to "Have a banana or dates before you start. After, drink water, nimbu pani or ORS to replace sweat, then eat a protein-rich meal."
)

// Pixel stick figure poses on a 32x32 grid. Points: head, shoulder, hip, left hand, right hand, left foot, right foot (x,y each). Two frames each.
val poses = listOf(
    listOf(intArrayOf(16,5,16,9,16,18,11,17,21,17,14,29,18,29), intArrayOf(16,5,16,9,16,18,7,4,25,4,8,29,24,29)),
    listOf(intArrayOf(16,5,16,9,16,18,12,12,20,12,14,29,18,29), intArrayOf(14,11,15,15,11,23,19,15,21,16,15,29,19,29)),
    listOf(intArrayOf(5,17,8,19,20,23,8,29,8,29,28,29,28,29), intArrayOf(5,24,8,25,20,27,10,29,10,29,28,29,28,29)),
    listOf(intArrayOf(16,5,16,9,16,18,13,19,19,19,14,29,18,29), intArrayOf(16,5,16,9,16,18,12,8,20,8,14,29,18,29)),
    listOf(intArrayOf(16,5,16,9,16,18,11,8,21,8,14,29,18,29), intArrayOf(16,5,16,9,16,18,12,1,20,1,14,29,18,29)),
    listOf(intArrayOf(16,5,16,9,16,18,12,17,20,17,14,29,18,29), intArrayOf(16,8,16,12,16,21,12,17,20,17,8,29,24,29)),
    listOf(intArrayOf(5,21,8,22,20,26,8,29,8,29,28,29,28,29), intArrayOf(5,21,8,22,20,24,8,29,8,29,28,29,28,29))
)

val exs = listOf(
    Ex("Push-ups", "Chest & Arms", 2, "Hands under shoulders. Lower your chest to the floor, then push back up. 3 sets of 10-15.", "Keep your body in one straight line."),
    Ex("Dumbbell Curl", "Chest & Arms", 3, "Stand tall, elbows at your sides. Curl the weights up, lower slowly. 3 sets of 12.", "Do not swing your back."),
    Ex("Shoulder Press", "Chest & Arms", 4, "Weights at shoulder height, press overhead, lower slowly. 3 sets of 10.", "Tighten your core."),
    Ex("Squats", "Legs", 1, "Feet shoulder-width apart. Sit back and down, then stand up. 3 sets of 15.", "Chest up, heels on the floor."),
    Ex("Lunges", "Legs", 5, "Step forward, lower the back knee near the floor, push back. 3 sets of 10 per leg.", "Front knee stays behind your toes."),
    Ex("Plank", "Core", 6, "Forearms on the floor, body straight. Hold 30-60 seconds, 3 times.", "Do not let your hips sag."),
    Ex("Mountain Climbers", "Core", 6, "In push-up position, drive your knees to your chest quickly. 3 rounds of 30 seconds.", "Keep your hips low."),
    Ex("Jumping Jacks", "Cardio", 0, "Jump your feet out as your arms go up, then back in. 3 rounds of 40 seconds.", "Land softly on your toes."),
    Ex("High Knees", "Cardio", 0, "Run in place, lifting knees to hip height. 3 rounds of 30 seconds.", "Pump your arms.")
)
