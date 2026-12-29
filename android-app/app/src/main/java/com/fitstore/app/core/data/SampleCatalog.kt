package com.fitstore.app.core.data

import com.fitstore.app.core.domain.CatalogIds
import com.fitstore.app.core.model.Category
import com.fitstore.app.core.model.Product
import com.fitstore.app.core.model.ProductShape
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

@Singleton
class SampleCatalogRepository @Inject constructor() : CatalogRepository {
    override suspend fun products(): List<Product> {
        delay(350)
        return SampleProducts
    }

    override suspend fun product(id: Long): Product? = SampleProducts.find { it.id == id }
}

val SampleProducts: List<Product> = listOf(
    Product(
        CatalogIds.WHEY, "Whey Protein 1kg", "24 g protein per scoop",
        "High quality whey protein isolate that mixes smoothly with water or milk. Take one scoop after training, or whenever a meal falls short on protein.",
        2499, 2999, Category.Nutrition, ProductShape.Tub, 0xFFB08BFF, 4.6f, 1284,
        listOf("Chocolate", "Vanilla", "Mango"), "Flavour",
        listOf("Protein" to "24 g per scoop", "Servings" to "30", "Contains" to "Milk, soy lecithin"),
    ),
    Product(
        CatalogIds.CREATINE, "Creatine Monohydrate", "Pure creatine, no flavour",
        "Pure creatine for strength gains. Stir 3 g into any drink once a day. Timing does not matter, being regular does.",
        899, 1199, Category.Nutrition, ProductShape.Tub, 0xFF5CC8F5, 4.7f, 942,
        listOf("100 g", "250 g"), "Size",
        listOf("Serving" to "3 g a day", "Servings" to "33", "Suitable for" to "Vegetarians and vegans"),
    ),
    Product(
        3L, "Adjustable Dumbbells", "5 to 50 kg in one pair",
        "One pair that replaces a full rack. Turn the dial to change the weight in seconds. The set comes with a storage tray.",
        15999, 19999, Category.Strength, ProductShape.Dumbbell, 0xFFFF7A4D, 4.8f, 317,
        facts = listOf("Range" to "5 to 50 kg", "Steps" to "2.5 kg", "In the box" to "2 dumbbells, 2 trays"),
    ),
    Product(
        CatalogIds.BANDS, "Resistance Bands Set", "5 levels, light to heavy",
        "Five bands with a door anchor, handles and a carry bag. Good for rows, presses and warm-ups at home or away.",
        599, 899, Category.Strength, ProductShape.Bands, 0xFFA9D65C, 4.4f, 2106,
        facts = listOf("Levels" to "5 to 25 kg", "Material" to "Natural latex", "In the box" to "5 bands, anchor, handles"),
    ),
    Product(
        CatalogIds.YOGA_MAT, "Yoga Mat", "Non-slip, 6 mm thick",
        "Non-slip premium yoga mat that stays put on tile and wood. Wipe it clean with a damp cloth.",
        1299, 1599, Category.Mobility, ProductShape.Mat, 0xFF58C9A8, 4.5f, 873,
        listOf("Sea green", "Charcoal"), "Colour",
        listOf("Size" to "183 x 61 cm", "Thickness" to "6 mm", "Weight" to "1.1 kg"),
    ),
    Product(
        CatalogIds.SHOES, "Road Running Shoes", "Soft cushioning for daily runs",
        "A light daily trainer with a wide toe box and a breathable upper. Made for road distances from 3 to 15 km.",
        3499, 4999, Category.Running, ProductShape.Shoe, 0xFF4DA8FF, 4.3f, 658,
        listOf("UK 7", "UK 8", "UK 9", "UK 10"), "Size",
        listOf("Drop" to "8 mm", "Weight" to "248 g, UK 8", "Surface" to "Road and track"),
    ),
    Product(
        CatalogIds.BOTTLE, "Marked Water Bottle", "1 litre, leakproof",
        "Hour marks on the side show how much is left to drink. The steel body keeps water cold for 12 hours.",
        649, 799, Category.Accessories, ProductShape.Bottle, 0xFF39B5C9, 4.5f, 1530,
        facts = listOf("Capacity" to "1 L", "Material" to "Steel, BPA-free lid", "Care" to "Hand wash"),
    ),
    Product(
        8L, "Protein Bars, box of 12", "20 g protein each",
        "A snack that holds you over between meals. Soft inside, with no added sugar.",
        1080, 1200, Category.Nutrition, ProductShape.Bar, 0xFFE8A24A, 4.2f, 764,
        listOf("Peanut", "Cocoa", "Coffee"), "Flavour",
        listOf("Protein" to "20 g per bar", "Energy" to "212 kcal", "Contains" to "Milk, peanut"),
    ),
    Product(
        9L, "Heart Rate Chest Strap", "Live beats over Bluetooth",
        "Reads your heart rate at the chest, where it is steadiest during hard intervals. Pairs with FitStore during runs and workouts.",
        2799, 3499, Category.Running, ProductShape.Strap, 0xFFFF6B8B, 4.4f, 402,
        listOf("S/M", "L/XL"), "Size",
        listOf("Battery" to "About 400 hours", "Connection" to "Bluetooth", "Water" to "Sweat and rain safe"),
    ),
    Product(
        10L, "Hex Dumbbell Pair", "Rubber coated, will not roll",
        "Rubber heads protect your floor and your ears. The shaped steel handle stays steady in a sweaty grip.",
        1899, 2299, Category.Strength, ProductShape.Dumbbell, 0xFF8A93A8, 4.6f, 540,
        listOf("5 kg", "7.5 kg", "10 kg"), "Weight",
        listOf("Sold as" to "Pair", "Coating" to "Rubber", "Handle" to "Knurled steel"),
    ),
)
