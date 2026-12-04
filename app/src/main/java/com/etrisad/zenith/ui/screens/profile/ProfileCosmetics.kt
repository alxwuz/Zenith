package com.etrisad.zenith.ui.screens.profile

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor

// Avatar borders and profile/hero shapes the user can show on their profile.
enum class BorderEffect { NONE, SPIN, SHINE, PULSE, WAVE }

data class AvatarBorder(
    val id: String,
    val name: String,
    val colors: List<Color>,
    val effect: BorderEffect = BorderEffect.NONE
)

val AVATAR_BORDERS = listOf(
    AvatarBorder("ember", "Ember", listOf(Color(0xFFFF7043))),
    AvatarBorder("tide", "Tide", listOf(Color(0xFF29B6F6))),
    AvatarBorder("leaf", "Leaf", listOf(Color(0xFF66BB6A))),
    AvatarBorder("violet", "Violet", listOf(Color(0xFF7E57C2))),
    AvatarBorder("rose", "Rose", listOf(Color(0xFFEC407A)), BorderEffect.SHINE),
    AvatarBorder("moss", "Moss", listOf(Color(0xFF9CCC65), Color(0xFF2E7D32))),
    AvatarBorder("gold", "Gold", listOf(Color(0xFFFFE082), Color(0xFFFF8F00))),
    AvatarBorder("frost", "Frost", listOf(Color(0xFF80DEEA), Color(0xFF00838F))),
    AvatarBorder("magma", "Magma", listOf(Color(0xFFFF8A65), Color(0xFFBF360C))),
    AvatarBorder("lagoon", "Lagoon", listOf(Color(0xFF4DD0E1), Color(0xFF0D47A1)), BorderEffect.SPIN),
    AvatarBorder(
        "dusk", "Dusk",
        listOf(Color(0xFFCE93D8), Color(0xFF7B1FA2), Color(0xFF311B92))
    ),
    AvatarBorder(
        "sunset", "Sunset",
        listOf(Color(0xFFFFD54F), Color(0xFFFF7043), Color(0xFFAD1457))
    ),
    AvatarBorder(
        "ocean", "Ocean",
        listOf(Color(0xFF80DEEA), Color(0xFF1E88E5), Color(0xFF0D47A1))
    ),
    AvatarBorder(
        "forest", "Forest",
        listOf(Color(0xFFAED581), Color(0xFF43A047), Color(0xFF1B5E20))
    ),
    AvatarBorder(
        "candy", "Candy",
        listOf(Color(0xFFF48FB1), Color(0xFFEC407A), Color(0xFF880E4F)),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "treasure", "Treasure",
        listOf(
            Color(0xFFFFF176), Color(0xFFFFC107),
            Color(0xFFFF8F00), Color(0xFFE65100)
        )
    ),
    AvatarBorder(
        "aurora", "Aurora",
        listOf(
            Color(0xFFA7FFEB), Color(0xFF4DD0E1),
            Color(0xFF7B1FA2), Color(0xFF311B92)
        )
    ),
    AvatarBorder(
        "inferno", "Inferno",
        listOf(
            Color(0xFFFFD180), Color(0xFFFF7043),
            Color(0xFFD84315), Color(0xFF3E2723)
        )
    ),
    AvatarBorder(
        "glacier", "Glacier",
        listOf(
            Color(0xFFE1F5FE), Color(0xFF80DEEA),
            Color(0xFF00838F), Color(0xFF004D40)
        )
    ),
    AvatarBorder(
        "spring", "Spring",
        listOf(
            Color(0xFFF0F4C3), Color(0xFFAED581),
            Color(0xFF689F38), Color(0xFF33691E)
        ),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "crimson_flame", "Crimson Flame",
        listOf(
            Color(0xFFE91E63), Color(0xFFFF4081), Color(0xFFFF1744),
            Color(0xFFFF5722), Color(0xFFFFAB00)
        ),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "solar_flare", "Solar Flare",
        listOf(
            Color(0xFFFF4081), Color(0xFFFF1744), Color(0xFFFF6D00),
            Color(0xFFFFAB00), Color(0xFFFFD600)
        ),
        BorderEffect.SHINE
    ),
    AvatarBorder(
        "emerald_forest", "Emerald Forest",
        listOf(
            Color(0xFFFFD600), Color(0xFF76FF03), Color(0xFF00C853),
            Color(0xFF69F0AE), Color(0xFF00B8D4)
        ),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "ocean_wave", "Ocean Wave",
        listOf(
            Color(0xFF69F0AE), Color(0xFF00B8D4), Color(0xFF2979FF),
            Color(0xFF3F51B5), Color(0xFF6200EA)
        ),
        BorderEffect.SHINE
    ),
    AvatarBorder(
        "royal_amethyst", "Royal Amethyst",
        listOf(
            Color(0xFF2979FF), Color(0xFF651FFF), Color(0xFF6200EA),
            Color(0xFFD500F9), Color(0xFFFF007F)
        ),
        BorderEffect.SPIN
    )
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
data class ProfileShapeDef(
    val id: String,
    val name: String,
    val shapeResolver: @Composable () -> Shape
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val PROFILE_SHAPES = listOf(
    ProfileShapeDef("circle", "Circle") { CircleShape },
    ProfileShapeDef("square", "Square") { MaterialShapes.Square.toShape() },
    ProfileShapeDef("pill", "Pill") { MaterialShapes.Pill.toShape() },
    ProfileShapeDef("pentagon", "Pentagon") { MaterialShapes.Pentagon.toShape() },
    ProfileShapeDef("gem", "Gem") { MaterialShapes.Gem.toShape() },
    ProfileShapeDef("cookie7", "Cookie 7") { MaterialShapes.Cookie7Sided.toShape() },
    ProfileShapeDef("sunny", "Sunny") { MaterialShapes.Sunny.toShape() },
    ProfileShapeDef("slanted", "Slanted") { MaterialShapes.Slanted.toShape() },
    ProfileShapeDef("arch", "Arch") { MaterialShapes.Arch.toShape() },
    ProfileShapeDef("burst", "Burst") { MaterialShapes.Burst.toShape() },
    ProfileShapeDef("puffy", "Puffy") { MaterialShapes.Puffy.toShape() },
    ProfileShapeDef("bun", "Bun") { MaterialShapes.Bun.toShape() },
    ProfileShapeDef("pixel", "Pixel Circle") { MaterialShapes.PixelCircle.toShape() },
    ProfileShapeDef("flower", "Flower") { MaterialShapes.Flower.toShape() },
    ProfileShapeDef("cookie12", "Cookie 12") { MaterialShapes.Cookie12Sided.toShape() },
    ProfileShapeDef("clover", "Clover 4") { MaterialShapes.Clover4Leaf.toShape() },
    ProfileShapeDef("verysunny", "Very Sunny") { MaterialShapes.VerySunny.toShape() }
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileShapeDef.resolveShape(): Shape = shapeResolver()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val HERO_SHAPES = listOf(
    ProfileShapeDef("sunny", "Sunny") { MaterialShapes.Sunny.toShape() },
    ProfileShapeDef("cookie4", "Cookie 4") { MaterialShapes.Cookie4Sided.toShape() },
    ProfileShapeDef("softburst", "Soft Burst") { MaterialShapes.SoftBurst.toShape() },
    ProfileShapeDef("burst", "Burst") { MaterialShapes.Burst.toShape() },
    ProfileShapeDef("flower", "Flower") { MaterialShapes.Flower.toShape() },
    ProfileShapeDef("clover8", "Clover 8") { MaterialShapes.Clover8Leaf.toShape() },
    ProfileShapeDef("softboom", "Soft Boom") { MaterialShapes.SoftBoom.toShape() },
    ProfileShapeDef("boom", "Boom") { MaterialShapes.Boom.toShape() },
    ProfileShapeDef("cookie6", "Cookie 6") { MaterialShapes.Cookie6Sided.toShape() },
    ProfileShapeDef("cookie7", "Cookie 7") { MaterialShapes.Cookie7Sided.toShape() },
    ProfileShapeDef("cookie9", "Cookie 9") { MaterialShapes.Cookie9Sided.toShape() },
    ProfileShapeDef("cookie12", "Cookie 12") { MaterialShapes.Cookie12Sided.toShape() },
    ProfileShapeDef("verysunny", "Very Sunny") { MaterialShapes.VerySunny.toShape() }
)

fun borderBrushFor(border: AvatarBorder): Brush =
    if (border.colors.size == 1) SolidColor(border.colors.first())
    else Brush.sweepGradient(border.colors + border.colors.first())
