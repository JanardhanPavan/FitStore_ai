package com.fitstore.app.core.data

import com.fitstore.app.core.model.Equipment
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.Motion
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.PlannedExercise
import com.fitstore.app.core.model.WorkoutPlan

private fun ex(
    id: String, name: String, muscle: Muscle, also: List<Muscle>, equipment: Equipment, motion: Motion, met: Float,
    coached: Boolean = false, timed: Boolean = false, vararg steps: String,
) = Exercise(id, name, muscle, also, equipment, motion, steps.toList(), met, coached, timed)

/** Every exercise in the app. Those marked coached can use the live camera coach. */
val SampleExercises: List<Exercise> = listOf(
    // Legs
    ex("squat", "Bodyweight squat", Muscle.Legs, listOf(Muscle.Glutes, Muscle.Core), Equipment.None, Motion.Squat, 5f, true, false,
        "Stand with your feet a little wider than your hips.", "Sit back and down until your thighs are level with the floor.", "Push through your whole foot to stand up."),
    ex("goblet", "Goblet squat", Muscle.Legs, listOf(Muscle.Glutes, Muscle.Core), Equipment.Dumbbells, Motion.Squat, 5.5f, true, false,
        "Hold one dumbbell upright against your chest.", "Sit down between your knees and keep your chest tall.", "Stand up without letting the weight drift forward."),
    ex("sumo", "Sumo squat", Muscle.Legs, listOf(Muscle.Glutes), Equipment.None, Motion.Squat, 5f, true, false,
        "Stand with your feet wide and toes turned out.", "Sit straight down, pushing your knees out over your toes.", "Squeeze your glutes to stand up."),
    ex("jumpsquat", "Jump squat", Muscle.Legs, listOf(Muscle.Glutes, Muscle.Core), Equipment.None, Motion.Squat, 8f, true, false,
        "Stand with your feet hip width apart.", "Squat down, then jump straight up.", "Land softly and go straight into the next squat."),
    ex("lunge", "Reverse lunge", Muscle.Legs, listOf(Muscle.Glutes), Equipment.None, Motion.Lunge, 5f, true, false,
        "Stand tall, then step one foot straight back.", "Lower your back knee until it is just above the floor.", "Push through your front foot to return, then switch sides."),
    ex("forwardlunge", "Forward lunge", Muscle.Legs, listOf(Muscle.Glutes), Equipment.None, Motion.Lunge, 5f, true, false,
        "Stand tall, then take a long step forward.", "Lower until both knees bend to a right angle.", "Push back to the start, then switch legs."),
    ex("splitsquat", "Dumbbell split squat", Muscle.Legs, listOf(Muscle.Glutes), Equipment.Dumbbells, Motion.Lunge, 5.5f, true, false,
        "Hold a dumbbell in each hand and stand in a long stride.", "Drop your back knee straight down.", "Drive up through your front foot. Finish one side, then the other."),
    // Glutes
    ex("deadlift", "Romanian deadlift", Muscle.Glutes, listOf(Muscle.Legs, Muscle.Back), Equipment.Barbell, Motion.Deadlift, 6f, false, false,
        "Hold the bar against your thighs with soft knees.", "Push your hips back and keep the bar close to your legs.", "Stand up by driving your hips forward."),
    ex("dbdeadlift", "Dumbbell Romanian deadlift", Muscle.Glutes, listOf(Muscle.Legs, Muscle.Back), Equipment.Dumbbells, Motion.Deadlift, 5.5f, false, false,
        "Hold the dumbbells in front of your thighs.", "Hinge at the hips with a flat back until you feel your hamstrings.", "Squeeze your glutes to stand tall."),
    ex("bridge", "Glute bridge", Muscle.Glutes, listOf(Muscle.Core), Equipment.None, Motion.Bridge, 3.8f, false, false,
        "Lie on your back with your knees bent.", "Lift your hips until your body makes one straight line.", "Lower slowly without resting on the floor."),
    ex("singlebridge", "Single-leg glute bridge", Muscle.Glutes, listOf(Muscle.Legs, Muscle.Core), Equipment.None, Motion.Bridge, 4f, false, false,
        "Lie on your back with one foot flat and the other leg straight up.", "Drive through the flat foot to lift your hips.", "Lower slowly, finish the side, then switch."),
    // Chest
    ex("pushup", "Push-up", Muscle.Chest, listOf(Muscle.Triceps, Muscle.Core), Equipment.None, Motion.PushUp, 5f, true, false,
        "Set your hands under your shoulders with your body straight.", "Lower your chest until your elbows pass a right angle.", "Press the floor away and keep your hips in line."),
    ex("widepushup", "Wide push-up", Muscle.Chest, listOf(Muscle.Shoulders, Muscle.Core), Equipment.None, Motion.PushUp, 5f, true, false,
        "Place your hands wider than your shoulders.", "Lower your chest towards the floor between your hands.", "Press back up, keeping your body in one line."),
    ex("inclinepushup", "Incline push-up", Muscle.Chest, listOf(Muscle.Triceps, Muscle.Shoulders), Equipment.None, Motion.PushUp, 4f, true, false,
        "Put your hands on a bench, bed or sturdy table.", "Lower your chest to the edge.", "Press away until your arms are straight. Easier than a floor push-up."),
    ex("declinepushup", "Decline push-up", Muscle.Chest, listOf(Muscle.Shoulders, Muscle.Triceps), Equipment.None, Motion.PushUp, 5.5f, true, false,
        "Put your feet on a bench and your hands on the floor.", "Lower your chest towards the floor.", "Press back up. This works the upper chest more."),
    ex("floorpress", "Dumbbell floor press", Muscle.Chest, listOf(Muscle.Triceps), Equipment.Dumbbells, Motion.FloorPress, 5f, false, false,
        "Lie on the floor with a dumbbell in each hand.", "Lower until your upper arms touch the floor.", "Press up until your arms are straight."),
    ex("benchpress", "Dumbbell bench press", Muscle.Chest, listOf(Muscle.Triceps, Muscle.Shoulders), Equipment.Dumbbells, Motion.FloorPress, 5.5f, false, false,
        "Lie on a bench with a dumbbell in each hand over your chest.", "Lower until the weights are level with your chest.", "Press up and slightly together."),
    // Back
    ex("row", "Dumbbell row", Muscle.Back, listOf(Muscle.Biceps), Equipment.Dumbbells, Motion.Row, 5f, true, false,
        "Hinge forward with a flat back.", "Pull the dumbbells towards your hips.", "Lower until your arms are straight."),
    ex("bandrow", "Band row", Muscle.Back, listOf(Muscle.Biceps), Equipment.Bands, Motion.Row, 4f, true, false,
        "Anchor the band at waist height and step back.", "Pull your elbows past your sides.", "Let the band return slowly."),
    ex("pullup", "Pull-up", Muscle.Back, listOf(Muscle.Biceps, Muscle.Core), Equipment.Bar, Motion.PullUp, 6.5f, true, false,
        "Hang from the bar with straight arms, palms facing away.", "Pull until your chin is over the bar.", "Lower all the way down with control."),
    ex("chinup", "Chin-up", Muscle.Back, listOf(Muscle.Biceps), Equipment.Bar, Motion.PullUp, 6.5f, true, false,
        "Hang from the bar with your palms facing you.", "Pull your chest towards the bar.", "Lower slowly until your arms are straight."),
    ex("bentrow", "Barbell bent-over row", Muscle.Back, listOf(Muscle.Biceps, Muscle.Glutes), Equipment.Barbell, Motion.Row, 6f, true, false,
        "Hold the bar and hinge forward with a flat back.", "Pull the bar to your belly button.", "Lower until your arms are straight."),
    // Shoulders
    ex("press", "Overhead press", Muscle.Shoulders, listOf(Muscle.Triceps, Muscle.Core), Equipment.Dumbbells, Motion.Press, 5f, false, false,
        "Hold the dumbbells at shoulder height.", "Press straight up without leaning back.", "Lower with control to your shoulders."),
    ex("arnold", "Arnold press", Muscle.Shoulders, listOf(Muscle.Triceps), Equipment.Dumbbells, Motion.Press, 5f, false, false,
        "Start with the dumbbells in front of your shoulders, palms facing you.", "Turn your palms forward as you press up.", "Reverse the turn on the way down."),
    ex("raise", "Front raise", Muscle.Shoulders, emptyList(), Equipment.Dumbbells, Motion.Raise, 3.5f, false, false,
        "Hold the dumbbells in front of your thighs.", "Raise them to shoulder height with nearly straight arms.", "Take two seconds to lower them."),
    // Biceps
    ex("curl", "Biceps curl", Muscle.Biceps, emptyList(), Equipment.Dumbbells, Motion.Curl, 3.5f, true, false,
        "Stand tall with your elbows at your sides.", "Curl the weights to your shoulders.", "Lower for two seconds without swinging."),
    ex("hammercurl", "Hammer curl", Muscle.Biceps, emptyList(), Equipment.Dumbbells, Motion.Curl, 3.5f, true, false,
        "Hold the dumbbells with your palms facing each other.", "Curl up, keeping your thumbs on top.", "Lower slowly with your elbows still."),
    ex("bandcurl", "Band curl", Muscle.Biceps, emptyList(), Equipment.Bands, Motion.Curl, 3f, true, false,
        "Stand on the band and hold the ends, palms forward.", "Curl your hands to your shoulders.", "Lower against the pull of the band."),
    ex("barcurl", "Barbell curl", Muscle.Biceps, emptyList(), Equipment.Barbell, Motion.Curl, 4f, true, false,
        "Hold the bar at hip height, hands shoulder width apart.", "Curl it to your chest without leaning back.", "Lower all the way down."),
    // Triceps
    ex("diamond", "Diamond push-up", Muscle.Triceps, listOf(Muscle.Chest, Muscle.Core), Equipment.None, Motion.PushUp, 5.5f, true, false,
        "Put your hands together under your chest, thumbs and fingers touching.", "Lower your chest to your hands with your elbows close.", "Press back up."),
    ex("extension", "Overhead triceps extension", Muscle.Triceps, emptyList(), Equipment.Dumbbells, Motion.Extension, 3.5f, true, false,
        "Hold a dumbbell straight above your head.", "Bend your elbow to lower it behind your head.", "Straighten your arm without moving your elbow. Stand side-on to the camera."),
    ex("bandextension", "Band triceps extension", Muscle.Triceps, emptyList(), Equipment.Bands, Motion.Extension, 3f, true, false,
        "Stand on the band and hold the end above your head.", "Lower your hand behind your head.", "Press up until your arm is straight."),
    ex("closepress", "Close-grip floor press", Muscle.Triceps, listOf(Muscle.Chest), Equipment.Dumbbells, Motion.FloorPress, 4.5f, false, false,
        "Lie down with the dumbbells together over your chest.", "Lower with your elbows close to your body.", "Press up until your arms are straight."),
    // Core
    ex("plank", "Plank", Muscle.Core, listOf(Muscle.Shoulders), Equipment.None, Motion.Plank, 3.8f, true, true,
        "Rest on your forearms with elbows under your shoulders.", "Squeeze your glutes and keep one straight line.", "Breathe slowly and hold."),
    ex("crunch", "Crunch", Muscle.Core, emptyList(), Equipment.None, Motion.Crunch, 3.8f, false, false,
        "Lie on your back with your knees bent.", "Curl your shoulders off the floor, reaching for your knees.", "Lower slowly without resting your head."),
    ex("bicycle", "Bicycle crunch", Muscle.Core, emptyList(), Equipment.None, Motion.Crunch, 4.5f, false, false,
        "Lie on your back with your hands by your ears.", "Bring one elbow towards the opposite knee as the other leg straightens.", "Switch sides in a slow pedalling motion."),
)

private fun plan(id: String, name: String, focus: String, minutes: Int, vararg items: PlannedExercise) = WorkoutPlan(id, name, focus, minutes, items.toList())

private fun item(id: String, sets: Int, reps: Int, kg: Float = 0f) = PlannedExercise(SampleExercises.first { it.id == id }, sets, reps, kg)

val SamplePlans: List<WorkoutPlan> = listOf(
    plan("lower", "Lower body strength", "Legs and glutes", 42, item("goblet", 4, 10, 16f), item("deadlift", 4, 8, 40f), item("lunge", 3, 10), item("bridge", 3, 15), item("plank", 3, 40)),
    plan("push", "Push day", "Chest, shoulders and arms", 38, item("pushup", 4, 12), item("floorpress", 4, 10, 14f), item("press", 3, 10, 10f), item("raise", 3, 12, 5f)),
    plan("pull", "Pull day", "Back and arms", 40, item("pullup", 4, 6), item("row", 4, 10, 16f), item("bandrow", 3, 15), item("curl", 3, 12, 8f)),
    plan("home", "No-equipment express", "Full body at home", 20, item("squat", 3, 15), item("pushup", 3, 10), item("lunge", 3, 10), item("plank", 3, 30)),
)
