package com.ningfive.healthapp.data.local.db

import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodUnitOption

/**
 * Built-in local Chinese food database (120+ everyday items with 6-dimension nutrition:
 * kcal, carbs, protein, fat, fiber, minerals, vitamins per 100g + household units)
 * and 32 common exercises with MET values.
 */
object SeedDataProvider {

    private fun food(
        name: String,
        cat: FoodCategory,
        kcal: Float,
        carbs: Float,
        protein: Float,
        fat: Float,
        fiber: Float,
        minerals: Float,
        vitamins: Float,
        unit: String,
        grams: Float,
        extra: List<Pair<String, Float>> = emptyList()
    ): FoodItemEntity = FoodItemEntity(
        name = name,
        category = cat.name,
        kcalPer100g = kcal,
        carbsPer100g = carbs,
        proteinPer100g = protein,
        fatPer100g = fat,
        fiberPer100g = fiber,
        mineralsPer100g = minerals,
        vitaminsPer100g = vitamins,
        defaultUnitName = unit,
        gramsPerUnit = grams,
        extraUnitsJson = FoodItemEntity.encodeUnits(extra.map { FoodUnitOption(it.first, it.second) })
    )

    fun defaultFoods(): List<FoodItemEntity> = listOf(
        // ==================== 1. 主食谷物 (18) ====================
        food("米饭", FoodCategory.STAPLE, 116f, 25.9f, 2.6f, 0.3f, 0.3f, 0.12f, 0.01f, "碗", 150f, listOf("大碗" to 220f, "半碗" to 75f)),
        food("糙米饭", FoodCategory.STAPLE, 111f, 23.0f, 2.6f, 0.9f, 1.8f, 0.28f, 0.04f, "碗", 150f, listOf("大碗" to 220f)),
        food("杂粮饭", FoodCategory.STAPLE, 120f, 25.2f, 3.2f, 0.7f, 2.1f, 0.32f, 0.05f, "碗", 150f, listOf("大碗" to 220f)),
        food("馒头", FoodCategory.STAPLE, 223f, 47.0f, 7.0f, 1.1f, 1.3f, 0.38f, 0.02f, "个", 100f, listOf("半个" to 50f)),
        food("全麦馒头", FoodCategory.STAPLE, 215f, 43.2f, 8.2f, 1.5f, 3.8f, 0.55f, 0.06f, "个", 100f),
        food("全麦吐司面包", FoodCategory.STAPLE, 246f, 43.5f, 9.8f, 3.4f, 5.5f, 0.65f, 0.06f, "片", 45f, listOf("两片" to 90f)),
        food("白吐司面包", FoodCategory.STAPLE, 266f, 49.4f, 8.8f, 3.6f, 2.4f, 0.52f, 0.03f, "片", 40f),
        food("即食燕麦片", FoodCategory.STAPLE, 377f, 66.9f, 13.7f, 6.7f, 10.1f, 0.85f, 0.08f, "勺", 30f, listOf("份" to 50f)),
        food("煮面条", FoodCategory.STAPLE, 110f, 24.2f, 3.1f, 0.4f, 0.8f, 0.18f, 0.02f, "碗", 250f, listOf("小碗" to 180f)),
        food("荞麦面（熟）", FoodCategory.STAPLE, 102f, 21.4f, 4.1f, 0.5f, 2.4f, 0.30f, 0.04f, "碗", 220f),
        food("蒸红薯", FoodCategory.STAPLE, 99f, 23.1f, 1.6f, 0.2f, 2.6f, 0.36f, 0.14f, "个", 180f, listOf("半个" to 90f)),
        food("蒸紫薯", FoodCategory.STAPLE, 106f, 24.8f, 1.8f, 0.2f, 3.0f, 0.42f, 0.16f, "个", 150f),
        food("煮玉米", FoodCategory.STAPLE, 112f, 22.8f, 4.0f, 1.2f, 2.9f, 0.35f, 0.09f, "根", 160f, listOf("半根" to 80f)),
        food("小米粥", FoodCategory.STAPLE, 46f, 8.4f, 1.4f, 0.7f, 0.4f, 0.10f, 0.02f, "碗", 250f),
        food("白米粥", FoodCategory.STAPLE, 46f, 9.9f, 1.1f, 0.3f, 0.1f, 0.06f, 0.01f, "碗", 250f),
        food("鲜肉大包", FoodCategory.STAPLE, 227f, 32.8f, 7.6f, 7.3f, 1.1f, 0.68f, 0.03f, "个", 100f),
        food("猪肉白菜饺子", FoodCategory.STAPLE, 218f, 27.6f, 8.4f, 8.2f, 1.4f, 0.72f, 0.05f, "个", 20f, listOf("份(10个)" to 200f)),
        food("油条", FoodCategory.STAPLE, 388f, 51.0f, 6.9f, 17.6f, 0.9f, 0.85f, 0.02f, "根", 65f),

        // ==================== 2. 肉蛋禽鱼 (18) ====================
        food("水煮鸡蛋", FoodCategory.MEAT_EGG, 144f, 1.1f, 13.3f, 9.5f, 0f, 0.48f, 0.09f, "个", 50f, listOf("两个" to 100f)),
        food("鸡蛋蛋白", FoodCategory.MEAT_EGG, 52f, 0.7f, 11.0f, 0.2f, 0f, 0.34f, 0.02f, "个", 35f),
        food("荷包蛋（煎）", FoodCategory.MEAT_EGG, 196f, 1.2f, 13.1f, 15.2f, 0f, 0.52f, 0.09f, "个", 55f),
        food("鸡胸肉（熟）", FoodCategory.MEAT_EGG, 151f, 0.5f, 30.8f, 2.8f, 0f, 0.58f, 0.06f, "份", 120f, listOf("掌心大小" to 150f)),
        food("去皮鸡腿肉（熟）", FoodCategory.MEAT_EGG, 172f, 0.4f, 26.2f, 7.2f, 0f, 0.55f, 0.06f, "个", 130f),
        food("瘦牛肉（熟）", FoodCategory.MEAT_EGG, 178f, 0.6f, 28.5f, 6.4f, 0f, 0.66f, 0.07f, "份", 100f, listOf("掌心大小" to 140f)),
        food("酱卤牛肉", FoodCategory.MEAT_EGG, 188f, 2.2f, 29.4f, 6.8f, 0f, 1.15f, 0.06f, "份", 80f, listOf("片" to 15f)),
        food("猪里脊肉（熟）", FoodCategory.MEAT_EGG, 165f, 0.5f, 27.6f, 5.4f, 0f, 0.62f, 0.08f, "份", 100f),
        food("五花肉（熟）", FoodCategory.MEAT_EGG, 395f, 0.8f, 14.5f, 37.0f, 0f, 0.46f, 0.05f, "份", 80f),
        food("瘦羊肉（熟）", FoodCategory.MEAT_EGG, 192f, 0.5f, 25.8f, 9.5f, 0f, 0.60f, 0.06f, "份", 100f),
        food("三文鱼", FoodCategory.MEAT_EGG, 182f, 0f, 20.4f, 10.8f, 0f, 0.64f, 0.11f, "块", 120f),
        food("基围虾/大虾（熟）", FoodCategory.MEAT_EGG, 99f, 0.9f, 20.9f, 1.1f, 0f, 0.78f, 0.05f, "只", 15f, listOf("份(10只)" to 150f)),
        food("巴沙鱼柳", FoodCategory.MEAT_EGG, 92f, 0.4f, 17.5f, 2.0f, 0f, 0.48f, 0.04f, "块", 150f),
        food("鲈鱼（清蒸）", FoodCategory.MEAT_EGG, 105f, 0.5f, 18.6f, 3.4f, 0f, 0.62f, 0.05f, "份", 150f),
        food("鳕鱼", FoodCategory.MEAT_EGG, 88f, 0f, 20.0f, 0.7f, 0f, 0.56f, 0.05f, "块", 120f),
        food("即食鸡胸肉肠", FoodCategory.MEAT_EGG, 132f, 4.5f, 20.2f, 3.6f, 0.4f, 0.95f, 0.03f, "根", 60f),
        food("鸭血", FoodCategory.MEAT_EGG, 55f, 0.5f, 11.4f, 0.8f, 0f, 0.58f, 0.04f, "份", 100f),
        food("金枪鱼罐头（水浸）", FoodCategory.MEAT_EGG, 108f, 0.2f, 24.0f, 1.0f, 0f, 0.72f, 0.06f, "罐", 140f),

        // ==================== 3. 豆奶制品 (12) ====================
        food("纯牛奶", FoodCategory.DAIRY_SOY, 64f, 4.8f, 3.2f, 3.6f, 0f, 0.42f, 0.06f, "盒", 250f, listOf("杯" to 200f)),
        food("脱脂纯牛奶", FoodCategory.DAIRY_SOY, 35f, 5.0f, 3.4f, 0.1f, 0f, 0.44f, 0.05f, "盒", 250f, listOf("杯" to 200f)),
        food("无糖酸奶", FoodCategory.DAIRY_SOY, 62f, 4.7f, 3.8f, 3.1f, 0f, 0.46f, 0.06f, "杯", 150f, listOf("小盒" to 100f)),
        food("希腊浓稠酸奶", FoodCategory.DAIRY_SOY, 97f, 4.0f, 9.0f, 5.0f, 0f, 0.48f, 0.07f, "杯", 120f),
        food("无糖豆浆", FoodCategory.DAIRY_SOY, 31f, 1.8f, 3.0f, 1.4f, 0.8f, 0.22f, 0.03f, "杯", 300f),
        food("嫩豆腐", FoodCategory.DAIRY_SOY, 55f, 2.8f, 5.0f, 2.5f, 0.3f, 0.36f, 0.03f, "块", 150f),
        food("北豆腐/老豆腐", FoodCategory.DAIRY_SOY, 98f, 3.2f, 12.2f, 4.8f, 0.5f, 0.52f, 0.04f, "块", 120f),
        food("卤豆腐干", FoodCategory.DAIRY_SOY, 140f, 4.9f, 16.2f, 6.2f, 0.8f, 0.96f, 0.04f, "块", 45f),
        food("千张/豆腐皮", FoodCategory.DAIRY_SOY, 244f, 8.8f, 24.5f, 12.8f, 1.0f, 0.65f, 0.04f, "份", 80f),
        food("腐竹（泡发）", FoodCategory.DAIRY_SOY, 185f, 8.5f, 18.2f, 8.8f, 0.6f, 0.42f, 0.03f, "份", 80f),
        food("低脂芝士片", FoodCategory.DAIRY_SOY, 248f, 5.2f, 22.0f, 15.2f, 0f, 1.45f, 0.09f, "片", 20f),
        food("毛豆（煮熟去壳）", FoodCategory.DAIRY_SOY, 131f, 10.5f, 13.1f, 5.0f, 4.0f, 0.68f, 0.11f, "份", 100f),

        // ==================== 4. 蔬菜菌菇 (18) ====================
        food("西兰花（焯水）", FoodCategory.VEGETABLE, 36f, 4.3f, 4.1f, 0.6f, 2.6f, 0.52f, 0.24f, "份", 150f, listOf("小朵" to 30f)),
        food("生菜", FoodCategory.VEGETABLE, 16f, 2.2f, 1.4f, 0.3f, 1.3f, 0.32f, 0.14f, "份", 100f),
        food("菠菜", FoodCategory.VEGETABLE, 28f, 4.5f, 2.6f, 0.3f, 2.2f, 0.78f, 0.26f, "份", 150f),
        food("黄瓜", FoodCategory.VEGETABLE, 16f, 2.9f, 0.8f, 0.2f, 0.5f, 0.24f, 0.10f, "根", 150f),
        food("番茄/西红柿", FoodCategory.VEGETABLE, 19f, 3.9f, 0.9f, 0.2f, 1.2f, 0.30f, 0.18f, "个", 180f),
        food("娃娃菜", FoodCategory.VEGETABLE, 17f, 3.1f, 1.4f, 0.2f, 1.0f, 0.36f, 0.16f, "份", 150f),
        food("油麦菜", FoodCategory.VEGETABLE, 20f, 2.8f, 1.4f, 0.4f, 1.4f, 0.42f, 0.17f, "份", 150f),
        food("冬瓜", FoodCategory.VEGETABLE, 12f, 2.6f, 0.4f, 0.2f, 0.7f, 0.18f, 0.12f, "份", 200f),
        food("胡萝卜", FoodCategory.VEGETABLE, 39f, 8.8f, 1.0f, 0.2f, 2.8f, 0.38f, 0.22f, "根", 120f),
        food("蒸土豆", FoodCategory.VEGETABLE, 77f, 17.2f, 2.0f, 0.2f, 1.8f, 0.44f, 0.14f, "个", 150f),
        food("蒸南瓜", FoodCategory.VEGETABLE, 26f, 5.3f, 0.7f, 0.1f, 0.8f, 0.26f, 0.16f, "块", 150f),
        food("金针菇", FoodCategory.VEGETABLE, 32f, 6.0f, 2.4f, 0.4f, 2.7f, 0.46f, 0.10f, "份", 100f),
        food("鲜香菇", FoodCategory.VEGETABLE, 26f, 5.2f, 2.2f, 0.3f, 3.3f, 0.42f, 0.11f, "份", 100f),
        food("杏鲍菇", FoodCategory.VEGETABLE, 35f, 7.6f, 1.5f, 0.2f, 2.1f, 0.38f, 0.08f, "份", 100f),
        food("木耳（水发）", FoodCategory.VEGETABLE, 27f, 6.0f, 1.5f, 0.2f, 2.6f, 0.48f, 0.06f, "份", 80f),
        food("海带丝", FoodCategory.VEGETABLE, 18f, 3.1f, 1.1f, 0.1f, 1.8f, 0.82f, 0.08f, "份", 100f),
        food("秋葵", FoodCategory.VEGETABLE, 37f, 7.1f, 2.0f, 0.2f, 3.2f, 0.48f, 0.18f, "份", 100f),
        food("紫甘蓝", FoodCategory.VEGETABLE, 31f, 7.4f, 1.4f, 0.2f, 2.1f, 0.36f, 0.24f, "份", 100f),

        // ==================== 5. 水果 (14) ====================
        food("苹果", FoodCategory.FRUIT, 53f, 13.7f, 0.4f, 0.2f, 2.4f, 0.18f, 0.12f, "个", 200f, listOf("小个" to 150f)),
        food("香蕉", FoodCategory.FRUIT, 93f, 22.0f, 1.4f, 0.2f, 2.6f, 0.42f, 0.14f, "根", 110f),
        food("蓝莓", FoodCategory.FRUIT, 57f, 14.5f, 0.7f, 0.3f, 2.4f, 0.16f, 0.22f, "盒", 125f, listOf("把" to 50f)),
        food("草莓", FoodCategory.FRUIT, 32f, 7.1f, 1.0f, 0.2f, 2.0f, 0.22f, 0.25f, "份", 150f, listOf("颗" to 20f)),
        food("圣女果", FoodCategory.FRUIT, 25f, 5.8f, 0.9f, 0.3f, 1.8f, 0.32f, 0.22f, "份", 150f, listOf("颗" to 15f)),
        food("橙子", FoodCategory.FRUIT, 48f, 11.1f, 0.8f, 0.2f, 2.4f, 0.24f, 0.24f, "个", 180f),
        food("梨", FoodCategory.FRUIT, 51f, 13.3f, 0.4f, 0.2f, 3.1f, 0.18f, 0.10f, "个", 220f),
        food("西瓜", FoodCategory.FRUIT, 31f, 6.8f, 0.6f, 0.1f, 0.4f, 0.15f, 0.11f, "块", 200f),
        food("火龙果", FoodCategory.FRUIT, 55f, 13.3f, 1.1f, 0.2f, 2.8f, 0.32f, 0.15f, "半个", 180f, listOf("个" to 360f)),
        food("猕猴桃", FoodCategory.FRUIT, 61f, 14.5f, 0.8f, 0.6f, 3.0f, 0.36f, 0.32f, "个", 90f),
        food("葡萄", FoodCategory.FRUIT, 45f, 10.3f, 0.5f, 0.2f, 0.9f, 0.20f, 0.12f, "份", 150f),
        food("柚子", FoodCategory.FRUIT, 42f, 9.5f, 0.8f, 0.2f, 1.0f, 0.22f, 0.20f, "瓣", 60f, listOf("份" to 200f)),
        food("桃子", FoodCategory.FRUIT, 42f, 10.1f, 0.9f, 0.1f, 1.5f, 0.22f, 0.12f, "个", 180f),
        food("牛油果", FoodCategory.FRUIT, 161f, 7.4f, 2.0f, 15.3f, 6.7f, 0.58f, 0.20f, "半个", 75f, listOf("个" to 150f)),

        // ==================== 6. 家常菜肴 (18) ====================
        food("番茄炒蛋", FoodCategory.HOME_DISH, 86f, 4.5f, 4.6f, 5.6f, 0.9f, 0.68f, 0.14f, "份", 200f, listOf("盘" to 300f)),
        food("青椒肉丝", FoodCategory.HOME_DISH, 142f, 5.2f, 11.2f, 8.6f, 1.2f, 0.88f, 0.16f, "份", 180f, listOf("盘" to 280f)),
        food("清炒时蔬", FoodCategory.HOME_DISH, 54f, 4.2f, 1.8f, 3.6f, 1.8f, 0.65f, 0.18f, "份", 180f, listOf("盘" to 260f)),
        food("白灼菜心", FoodCategory.HOME_DISH, 32f, 3.0f, 1.6f, 1.5f, 1.5f, 0.62f, 0.20f, "份", 180f),
        food("宫保鸡丁", FoodCategory.HOME_DISH, 168f, 10.5f, 12.8f, 8.4f, 1.1f, 0.96f, 0.08f, "份", 180f),
        food("麻婆豆腐", FoodCategory.HOME_DISH, 126f, 5.6f, 6.8f, 8.5f, 0.8f, 1.05f, 0.06f, "份", 200f),
        food("酸辣土豆丝", FoodCategory.HOME_DISH, 112f, 16.5f, 1.8f, 4.4f, 1.6f, 0.78f, 0.12f, "份", 180f),
        food("凉拌黄瓜", FoodCategory.HOME_DISH, 36f, 3.6f, 0.9f, 2.0f, 0.6f, 0.64f, 0.10f, "份", 150f),
        food("蒜蓉西兰花", FoodCategory.HOME_DISH, 64f, 5.0f, 3.8f, 3.4f, 2.4f, 0.72f, 0.22f, "份", 180f),
        food("紫菜蛋花汤", FoodCategory.HOME_DISH, 24f, 1.4f, 2.2f, 1.1f, 0.5f, 0.52f, 0.05f, "碗", 250f),
        food("红烧肉", FoodCategory.HOME_DISH, 340f, 7.5f, 11.8f, 29.5f, 0.2f, 0.95f, 0.05f, "份", 120f, listOf("块" to 30f)),
        food("鱼香肉丝", FoodCategory.HOME_DISH, 165f, 11.8f, 9.6f, 9.0f, 1.3f, 0.98f, 0.10f, "份", 180f),
        food("水煮牛肉", FoodCategory.HOME_DISH, 178f, 4.2f, 14.5f, 11.6f, 1.0f, 1.18f, 0.09f, "份", 220f),
        food("法式茄排", FoodCategory.HOME_DISH, 125f, 14.9f, 4.9f, 5.7f, 1.8f, 0.72f, 0.11f, "份", 150f, listOf("盘" to 250f)),
        food("鸡蛋羹", FoodCategory.HOME_DISH, 65f, 1.2f, 6.2f, 4.0f, 0f, 0.46f, 0.06f, "碗", 180f),
        food("鸡胸肉蔬菜沙拉", FoodCategory.HOME_DISH, 78f, 5.6f, 10.4f, 1.8f, 2.2f, 0.54f, 0.20f, "份", 260f),
        food("牛肉拉面（带汤）", FoodCategory.HOME_DISH, 115f, 18.2f, 5.4f, 2.4f, 0.8f, 0.85f, 0.04f, "碗", 450f),
        food("麻辣烫（清汤自选）", FoodCategory.HOME_DISH, 82f, 8.2f, 5.8f, 2.9f, 1.6f, 0.92f, 0.10f, "碗", 450f),

        // ==================== 7. 饮品咖啡 (10) ====================
        food("冰美式咖啡（无糖）", FoodCategory.DRINK, 3f, 0.4f, 0.2f, 0f, 0f, 0.06f, 0.01f, "杯", 350f),
        food("拿铁咖啡（无糖）", FoodCategory.DRINK, 44f, 3.6f, 2.4f, 2.2f, 0f, 0.28f, 0.04f, "杯", 350f),
        food("燕麦拿铁（无糖）", FoodCategory.DRINK, 42f, 5.4f, 1.0f, 1.8f, 0.6f, 0.22f, 0.03f, "杯", 350f),
        food("东方树叶/无糖茶", FoodCategory.DRINK, 0f, 0f, 0f, 0f, 0f, 0.03f, 0.02f, "瓶", 500f),
        food("无糖气泡水", FoodCategory.DRINK, 0f, 0f, 0f, 0f, 0f, 0.04f, 0f, "瓶", 480f),
        food("柠檬水（无糖）", FoodCategory.DRINK, 6f, 1.4f, 0.1f, 0f, 0.1f, 0.04f, 0.06f, "杯", 400f),
        food("乳清蛋白粉（冲饮粉）", FoodCategory.DRINK, 392f, 9.5f, 76.0f, 5.2f, 0.5f, 1.10f, 0.08f, "勺", 30f),
        food("珍珠奶茶（三分糖）", FoodCategory.DRINK, 72f, 12.2f, 1.1f, 2.1f, 0.2f, 0.12f, 0.01f, "杯", 500f),
        food("鲜榨橙汁", FoodCategory.DRINK, 45f, 10.4f, 0.7f, 0.2f, 0.2f, 0.22f, 0.22f, "杯", 300f),
        food("椰子水（纯）", FoodCategory.DRINK, 19f, 3.7f, 0.7f, 0.2f, 0.2f, 0.36f, 0.04f, "瓶", 330f),

        // ==================== 8. 零食坚果 (12) ====================
        food("原味巴旦木", FoodCategory.SNACK_NUT, 579f, 21.6f, 21.2f, 49.9f, 12.5f, 1.25f, 0.16f, "把", 20f, listOf("颗" to 1.2f)),
        food("核桃仁", FoodCategory.SNACK_NUT, 654f, 13.7f, 15.2f, 65.2f, 6.7f, 0.92f, 0.10f, "把", 20f, listOf("个" to 8f)),
        food("每日坚果", FoodCategory.SNACK_NUT, 536f, 26.5f, 14.8f, 41.2f, 7.5f, 0.85f, 0.12f, "袋", 25f),
        food("黑巧克力（85%）", FoodCategory.SNACK_NUT, 588f, 22.0f, 11.5f, 48.0f, 11.0f, 1.15f, 0.06f, "块", 10f),
        food("全麦苏打饼干", FoodCategory.SNACK_NUT, 425f, 69.5f, 9.6f, 12.0f, 4.2f, 0.98f, 0.03f, "包", 25f, listOf("片" to 8f)),
        food("魔芋爽", FoodCategory.SNACK_NUT, 118f, 7.5f, 1.2f, 8.8f, 3.2f, 1.85f, 0.02f, "袋", 18f),
        food("即食海苔", FoodCategory.SNACK_NUT, 340f, 42.0f, 35.0f, 3.5f, 16.0f, 2.40f, 0.25f, "包", 4.5f),
        food("牛肉干", FoodCategory.SNACK_NUT, 312f, 11.2f, 45.6f, 9.4f, 0.2f, 1.95f, 0.06f, "袋", 30f),
        food("薯片", FoodCategory.SNACK_NUT, 536f, 52.9f, 7.0f, 34.6f, 4.4f, 1.25f, 0.08f, "袋", 70f),
        food("无糖燕麦能量棒", FoodCategory.SNACK_NUT, 398f, 54.0f, 14.2f, 13.5f, 8.5f, 0.78f, 0.07f, "根", 35f),
        food("风干红枣", FoodCategory.SNACK_NUT, 276f, 67.8f, 3.2f, 0.5f, 6.2f, 0.64f, 0.18f, "颗", 8f),
        food("烤红薯干", FoodCategory.SNACK_NUT, 316f, 73.5f, 3.8f, 0.6f, 4.8f, 0.72f, 0.12f, "袋", 50f),

        // ==================== 9. 油脂调味 (6) ====================
        food("橄榄油", FoodCategory.OIL_SAUCE, 884f, 0f, 0f, 100.0f, 0f, 0.02f, 0.12f, "勺", 10f),
        food("食用植物油", FoodCategory.OIL_SAUCE, 899f, 0f, 0f, 99.9f, 0f, 0.01f, 0.08f, "勺", 10f),
        food("低脂油醋汁", FoodCategory.OIL_SAUCE, 42f, 7.2f, 1.2f, 0.8f, 0.2f, 1.60f, 0.02f, "勺", 15f),
        food("沙拉酱", FoodCategory.OIL_SAUCE, 665f, 6.8f, 1.2f, 71.0f, 0f, 0.92f, 0.04f, "勺", 15f),
        food("纯花生酱", FoodCategory.OIL_SAUCE, 594f, 19.6f, 25.0f, 50.0f, 6.0f, 0.96f, 0.09f, "勺", 15f),
        food("芝麻酱", FoodCategory.OIL_SAUCE, 618f, 16.5f, 19.2f, 52.7f, 5.9f, 1.48f, 0.08f, "勺", 15f)
    )

    fun defaultExercises(): List<ExerciseItemEntity> = listOf(
        // 有氧运动
        ExerciseItemEntity(name = "健走/快走", category = ExerciseCategory.CARDIO.name, metValue = 4.3f),
        ExerciseItemEntity(name = "户外跑步（慢跑）", category = ExerciseCategory.CARDIO.name, metValue = 8.0f),
        ExerciseItemEntity(name = "室内跑步机", category = ExerciseCategory.CARDIO.name, metValue = 7.5f),
        ExerciseItemEntity(name = "户外骑行", category = ExerciseCategory.CARDIO.name, metValue = 6.8f),
        ExerciseItemEntity(name = "动感单车", category = ExerciseCategory.CARDIO.name, metValue = 8.5f),
        ExerciseItemEntity(name = "跳绳", category = ExerciseCategory.CARDIO.name, metValue = 10.5f),
        ExerciseItemEntity(name = "游泳（自由泳/蛙泳）", category = ExerciseCategory.CARDIO.name, metValue = 7.8f),
        ExerciseItemEntity(name = "椭圆机", category = ExerciseCategory.CARDIO.name, metValue = 5.8f),
        ExerciseItemEntity(name = "划船机", category = ExerciseCategory.CARDIO.name, metValue = 7.0f),
        ExerciseItemEntity(name = "爬楼梯/爬坡走", category = ExerciseCategory.CARDIO.name, metValue = 7.2f),
        ExerciseItemEntity(name = "徒步登山", category = ExerciseCategory.CARDIO.name, metValue = 6.5f),

        // 力量训练
        ExerciseItemEntity(name = "器械力量训练", category = ExerciseCategory.STRENGTH.name, metValue = 5.0f),
        ExerciseItemEntity(name = "哑铃/杠铃训练", category = ExerciseCategory.STRENGTH.name, metValue = 5.5f),
        ExerciseItemEntity(name = "自重俯卧撑/引体", category = ExerciseCategory.STRENGTH.name, metValue = 6.0f),
        ExerciseItemEntity(name = "核心/腹肌训练", category = ExerciseCategory.STRENGTH.name, metValue = 4.5f),
        ExerciseItemEntity(name = "深蹲/下肢训练", category = ExerciseCategory.STRENGTH.name, metValue = 5.8f),

        // 球类运动
        ExerciseItemEntity(name = "羽毛球", category = ExerciseCategory.BALL.name, metValue = 5.8f),
        ExerciseItemEntity(name = "篮球", category = ExerciseCategory.BALL.name, metValue = 7.5f),
        ExerciseItemEntity(name = "乒乓球", category = ExerciseCategory.BALL.name, metValue = 4.2f),
        ExerciseItemEntity(name = "网球", category = ExerciseCategory.BALL.name, metValue = 7.0f),
        ExerciseItemEntity(name = "足球", category = ExerciseCategory.BALL.name, metValue = 8.0f),
        ExerciseItemEntity(name = "台球", category = ExerciseCategory.BALL.name, metValue = 2.5f),

        // 居家健身
        ExerciseItemEntity(name = "HIIT 高强度间歇", category = ExerciseCategory.HOME.name, metValue = 9.0f),
        ExerciseItemEntity(name = "有氧健身操/帕梅拉", category = ExerciseCategory.HOME.name, metValue = 6.5f),
        ExerciseItemEntity(name = "瑜伽", category = ExerciseCategory.HOME.name, metValue = 3.0f),
        ExerciseItemEntity(name = "普拉提", category = ExerciseCategory.HOME.name, metValue = 3.5f),
        ExerciseItemEntity(name = "拉伸放松", category = ExerciseCategory.HOME.name, metValue = 2.3f),
        ExerciseItemEntity(name = "健身环大冒险", category = ExerciseCategory.HOME.name, metValue = 5.2f),

        // 日常活动
        ExerciseItemEntity(name = "日常散步", category = ExerciseCategory.DAILY.name, metValue = 3.0f),
        ExerciseItemEntity(name = "通勤骑车", category = ExerciseCategory.DAILY.name, metValue = 4.5f),
        ExerciseItemEntity(name = "家务整理/打扫", category = ExerciseCategory.DAILY.name, metValue = 3.2f),
        ExerciseItemEntity(name = "遛狗", category = ExerciseCategory.DAILY.name, metValue = 3.3f)
    )
}
