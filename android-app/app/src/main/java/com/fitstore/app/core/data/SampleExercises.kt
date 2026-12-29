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

val SampleExercises: List<Exercise> = listOf(
    ex("squat", "Bodyweight squat", Muscle.Legs, listOf(Muscle.Glutes, Muscle.Core), Equipment.None, Motion.Squat, 5f, true, false,
        "Stand with your feet a little wider than your hips.", "Sit back and down until your thighs are level with the floor.", "Push through your whole foot to stand up."),
    ex("goblet", "Goblet squat", Muscle.Legs, listOf(Muscle.Glutes, Muscle.Core), Equipment.Dumbbells, Motion.Squat, 5.5f, true, false,
        "Hold one dumbbell upright against your chest.", "Sit down between your knees and keep your chest tall.", "Stand up without letting the weight drift forward."),
    ex("lunge", "Reverse lunge", Muscle.Legs, listOf(Muscle.Glutes), Equipment.None, Motion.Lunge, 5f, true, false,
        "Stand tall, then step one foot straight back.", "Lower your back knee until it is just above the floor.", "Push through your front foot to return, then switch sides."),
    ex("deadlift", "Romanian deadlift", Muscle.Glutes, listOf(Muscle.Legs, Muscle.Back), Equipment.Barbell, Motion.Deadlift, 6f, false, false,
        "Hold the bar against your thighs with soft knees.", "Push your hips back and keep the bar close to your legs.", "Stand up by driving your hips forward."),
    ex("bridge", "Glute bridge", Muscle.Glutes, listOf(Muscle.Core), Equipment.None, Motion.Bridge, 3.8f, false, false,
        "Lie on your back with your knees bent.", "Lift your hips until your body makes one straight line.", "Lower slowly without resting on the floor."),
    ex("pushup", "Push-up", Muscle.Chest, listOf(Muscle.Arms, Muscle.Core), Equipment.None, Motion.PushUp, 5f, true, false,
        "Set your hands under your shoulders with your body straight.", "Lower your chest until your elbows pass a right angle.", "Press the floor away and keep your hips in line."),
    ex("floorpress", "Dumbbell floor press", Muscle.Chest, listOf(Muscle.Arms), Equipment.Dumbbells, Motion.FloorPress, 5f, false, false,
        "Lie on the floor with a dumbbell in each hand.", "Lower until your upper arms touch the floor.", "Press up until your arms are straight."),
    ex("press", "Overhead press", Muscle.Shoulders, listOf(Muscle.Arms, Muscle.Core), Equipment.Dumbbells, Motion.Press, 5f, false, false,
        "Hold the dumbbells at shoulder height.", "Press straight up without leaning back.", "Lower with control to your shoulders."),
    ex("raise", "Front raise", Muscle.Shoulders, emptyList(), Equipment.Dumbbells, Motion.Raise, 3.5f, false, false,
        "Hold the dumbbells in front of your thighs.", "Raise them to shoulder height with nearly straight arms.", "Take two seconds to lower them."),
    ex("row", "Dumbbell row", Muscle.Back, listOf(Muscle.Arms), Equipment.Dumbbells, Motion.Row, 5f, false, false,
        "Hinge forward with a flat back.", "Pull the dumbbells towards your hips.", "Lower until your arms are straight."),
    ex("bandrow", "Band row", Muscle.Back, listOf(Muscle.Arms), Equipment.Bands, Motion.Row, 4f, false, false,
        "Anchor the band at waist height and step back.", "Pull your elbows past your sides.", "Let the band return slowly."),
    ex("pullup", "Pull-up", Muscle.Back, listOf(Muscle.Arms, Muscle.Core), Equipment.Bar, Motion.PullUp, 6.5f, false, false,
        "Hang from the bar with straight arms.", "Pull until your chin is over the bar.", "Lower all the way down with control."),
    ex("curl", "Biceps curl", Muscle.Arms, emptyList(), Equipment.Dumbbells, Motion.Curl, 3.5f, true, false,
        "Stand tall with your elbows at your sides.", "Curl the weights to your shoulders.", "Lower for two seconds without swinging."),
    ex("plank", "Plank", Muscle.Core, listOf(Muscle.Shoulders), Equipment.None, Motion.Plank, 3.8f, true, true,
        "Rest on your forearms with elbows under your shoulders.", "Squeeze your glutes and keep one straight line.", "Breathe slowly and hold."),
)

private fun plan(id: String, name: String, focus: String, minutes: Int, vararg items: PlannedExercise) = WorkoutPlan(id, name, focus, minutes, items.toList())

private fun item(id: String, sets: Int, reps: Int, kg: Float = 0f) = PlannedExercise(SampleExercises.first { it.id == id }, sets, reps, kg)

val SamplePlans: List<WorkoutPlan> = listOf(
    plan("lower", "Lower body strength", "Legs and glutes", 42, item("goblet", 4, 10, 16f), item("deadlift", 4, 8, 40f), item("lunge", 3, 10), item("bridge", 3, 15), item("plank", 3, 40)),
    plan("push", "Push day", "Chest, shoulders and arms", 38, item("pushup", 4, 12), item("floorpress", 4, 10, 14f), item("press", 3, 10, 10f), item("raise", 3, 12, 5f)),
    plan("pull", "Pull day", "Back and arms", 40, item("pullup", 4, 6), item("row", 4, 10, 16f), item("bandrow", 3, 15), item("curl", 3, 12, 8f)),
    plan("home", "No-equipment express", "Full body at home", 20, item("squat", 3, 15), item("pushup", 3, 10), item("lunge", 3, 10), item("plank", 3, 30)),
)
