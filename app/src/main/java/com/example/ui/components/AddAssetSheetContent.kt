package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ObjectType
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.BtnFillStart
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.TextTitle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddAssetSheetContent(
    onAddPrimitive: (ObjectType) -> Unit,
    onImport2DImage: () -> Unit,
    onImport3DModel: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Import Media & 3D Models",
            style = MaterialTheme.typography.titleSmall,
            color = IconDefault
        )

        ImportActionCard(
            testTag = "btn_import_2d_image",
            icon = Icons.Outlined.AddPhotoAlternate,
            title = "Import 2D Image (High-Res)",
            subtitle = "Lossless PNG/JPG/WebP standing flush on ground (Y = 0)",
            onClick = onImport2DImage
        )

        ImportActionCard(
            testTag = "btn_import_3d_model",
            icon = Icons.Outlined.ViewInAr,
            title = "Import 3D Model (.glb / .gltf / .obj)",
            subtitle = "Load external 3D meshes with auto ground alignment",
            onClick = onImport3DModel
        )

        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "3D Primitives",
            style = MaterialTheme.typography.titleSmall,
            color = IconDefault
        )

        val primitives = listOf(
            ObjectType.CUBE,
            ObjectType.SPHERE,
            ObjectType.CYLINDER,
            ObjectType.CONE,
            ObjectType.TORUS,
            ObjectType.PLANE
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            primitives.forEach { type ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(BtnFillStart)
                        .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                        .clickable { onAddPrimitive(type) }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                        .testTag("add_primitive_${type.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Category,
                        contentDescription = null,
                        tint = IconDefault,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextTitle
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportActionCard(
    testTag: String,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BtnFillEnd)
            .border(1.dp, BtnBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = IconActive,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextTitle
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = IconDefault
            )
        }
    }
}
