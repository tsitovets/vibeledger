package com.vibeledger.data

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.vibeledger.R

enum class TransactionType {
    EXPENSE,
    INCOME,
}

data class CategorySpec(
    val key: String,
    val type: TransactionType,
    @param:StringRes val labelRes: Int = 0,
    val customName: String? = null,
    val icon: ImageVector,
    val color: Color,
    val customEntityId: Long? = null,
) {
    val isCustom: Boolean
        get() = customEntityId != null
}

@Composable
fun CategorySpec.displayLabel(): String =
    customName ?: stringResource(labelRes)

data class CustomIconOption(
    val key: String,
    val icon: ImageVector,
)

object LedgerCategories {
    val customIconOptions: List<CustomIconOption> = listOf(
        CustomIconOption("star", Icons.Rounded.Star),
        CustomIconOption("cafe", Icons.Rounded.LocalCafe),
        CustomIconOption("shopping", Icons.Rounded.ShoppingBag),
        CustomIconOption("car", Icons.Rounded.DirectionsCar),
        CustomIconOption("home", Icons.Rounded.Home),
        CustomIconOption("pets", Icons.Rounded.Pets),
        CustomIconOption("fitness", Icons.Rounded.FitnessCenter),
        CustomIconOption("school", Icons.Rounded.School),
        CustomIconOption("work", Icons.Rounded.Work),
        CustomIconOption("gift", Icons.Rounded.CardGiftcard),
        CustomIconOption("travel", Icons.Rounded.Flight),
        CustomIconOption("sparkles", Icons.Rounded.AutoAwesome),
        CustomIconOption("health", Icons.Rounded.Favorite),
        CustomIconOption("restaurant", Icons.Rounded.Restaurant),
        CustomIconOption("entertainment", Icons.Rounded.SportsEsports),
        CustomIconOption("tech", Icons.Rounded.Devices),
        CustomIconOption("savings", Icons.Rounded.Savings),
    )

    val customColorOptions: List<Long> = listOf(
        0xFFE05A47L,
        0xFF3E7CB1L,
        0xFF0D7C5DL,
        0xFFD9822BL,
        0xFF8E5EA2L,
        0xFF00897BL,
        0xFFC24D6EL,
        0xFF5C6BC0L,
        0xFF0288D1L,
        0xFF2E7D32L,
        0xFFAD1457L,
        0xFF6D4C41L,
        0xFF455A64L,
    )

    val expenseCategories: List<CategorySpec> = listOf(
        CategorySpec(
            key = "exp_other",
            type = TransactionType.EXPENSE,
            labelRes = R.string.cat_exp_other,
            icon = Icons.Rounded.Category,
            color = Color(0xFF6B7B75),
        ),
    )

    val incomeCategories: List<CategorySpec> = listOf(
        CategorySpec(
            key = "inc_other",
            type = TransactionType.INCOME,
            labelRes = R.string.cat_inc_other,
            icon = Icons.Rounded.Category,
            color = Color(0xFF0D7C5D),
        ),
    )

    const val PROTECTED_EXPENSE_KEY = "exp_other"
    const val PROTECTED_INCOME_KEY = "inc_other"

    fun isProtected(key: String, type: TransactionType): Boolean =
        when (type) {
            TransactionType.EXPENSE -> key == PROTECTED_EXPENSE_KEY
            TransactionType.INCOME -> key == PROTECTED_INCOME_KEY
        }

    fun fallbackKeyFor(type: TransactionType): String =
        when (type) {
            TransactionType.EXPENSE -> PROTECTED_EXPENSE_KEY
            TransactionType.INCOME -> PROTECTED_INCOME_KEY
        }

    fun iconForKey(iconKey: String): ImageVector =
        customIconOptions.firstOrNull { it.key == iconKey }?.icon ?: Icons.Rounded.Star

    fun fromCustomEntity(entity: CustomCategoryEntity): CategorySpec =
        CategorySpec(
            key = entity.key,
            type = entity.type,
            customName = entity.name,
            icon = iconForKey(entity.iconKey),
            color = Color(entity.colorArgb),
            customEntityId = entity.id,
        )

    fun builtInFor(type: TransactionType): List<CategorySpec> =
        when (type) {
            TransactionType.EXPENSE -> expenseCategories
            TransactionType.INCOME -> incomeCategories
        }

    fun categoriesFor(
        type: TransactionType,
        customCategories: List<CustomCategoryEntity> = emptyList(),
        hiddenBuiltInKeys: Set<String> = emptySet(),
        categoryOverrides: List<CategoryOverrideEntity> = emptyList(),
    ): List<CategorySpec> {
        val overrideNames = categoryOverrides
            .filter { it.type == type }
            .associate { it.key to it.customName }
        val visibleBuiltIn = builtInFor(type)
            .filter { spec -> isProtected(spec.key, type) || spec.key !in hiddenBuiltInKeys }
            .map { spec ->
                val overriddenName = overrideNames[spec.key]
                if (overriddenName != null) spec.copy(customName = overriddenName) else spec
            }
        val customSpecs = customCategories
            .filter { it.type == type }
            .map { fromCustomEntity(it) }
        return visibleBuiltIn + customSpecs
    }

    fun findCategory(
        key: String,
        type: TransactionType,
        customCategories: List<CustomCategoryEntity> = emptyList(),
        categoryOverrides: List<CategoryOverrideEntity> = emptyList(),
    ): CategorySpec =
        categoriesFor(
            type = type,
            customCategories = customCategories,
            categoryOverrides = categoryOverrides,
        ).firstOrNull { it.key == key }
            ?: categoriesFor(
                type = type,
                customCategories = customCategories,
                categoryOverrides = categoryOverrides,
            ).first { it.key == fallbackKeyFor(type) }
}
