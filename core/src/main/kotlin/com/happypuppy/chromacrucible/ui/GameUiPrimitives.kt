package com.happypuppy.chromacrucible.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer

object GameUiPalette {
    val BG_CANVAS: Color = Color.valueOf("0B1020")
    val SURFACE_HUD: Color = Color(0.067f, 0.094f, 0.173f, 0.95f)
    val SURFACE_CARD: Color = Color(0.067f, 0.094f, 0.173f, 0.96f)
    val SURFACE_ELEVATED: Color = Color.valueOf("18223D")
    val BORDER_SUBTLE: Color = Color.valueOf("2B3A5C")
    val TOGGLE_OFF_TRACK: Color = Color.valueOf("334155")
    val SCRIM_MODAL: Color = Color(0.027f, 0.043f, 0.086f, 0.72f)

    val TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
    val TEXT_SECONDARY: Color = Color.valueOf("94A3B8")

    val ACCENT_PRIMARY: Color = Color.valueOf("22D3EE")
    val ACCENT_WARN: Color = Color.valueOf("F59E0B")
    val ACCENT_DANGER: Color = Color.valueOf("FB7185")
    val ACCENT_SUCCESS: Color = Color.valueOf("34D399")
    val ACCENT_VIOLET: Color = Color.valueOf("C084FC")

    val PIGMENT_RED: Color = Color.valueOf("F43F5E")
    val PIGMENT_GREEN: Color = Color.valueOf("34D399")
    val PIGMENT_BLUE: Color = Color.valueOf("38BDF8")

    val MEDAL_GOLD: Color = Color.valueOf("FBBF24")
    val MEDAL_SILVER: Color = Color.valueOf("CBD5E1")
    val MEDAL_BRONZE: Color = Color.valueOf("D97706")
}

object GameUiPrimitives {
    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        val r = radius.coerceAtMost(minOf(w, h) * 0.5f).coerceAtLeast(0f)
        shapes.color = color
        if (r <= 0.5f) {
            shapes.rect(x, y, w, h)
            return
        }
        shapes.rect(x, y + r, w, (h - 2f * r).coerceAtLeast(0f))
        shapes.rect(x + r, y, (w - 2f * r).coerceAtLeast(0f), r)
        shapes.rect(x + r, y + h - r, (w - 2f * r).coerceAtLeast(0f), r)
        shapes.arc(x + r, y + r, r, 180f, 90f, 12)
        shapes.arc(x + w - r, y + r, r, 270f, 90f, 12)
        shapes.arc(x + w - r, y + h - r, r, 0f, 90f, 12)
        shapes.arc(x + r, y + h - r, r, 90f, 90f, 12)
    }

    fun drawModalBackdropAndCard(
        shapes: ShapeRenderer,
        frame: UiViewportFrame,
        card: RectBounds,
        accentBorder: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(frame.leftX, frame.bottomY, frame.worldW, frame.worldH)
        drawRoundedRectFilled(shapes, card.x - 2f, card.y - 2f, card.w + 4f, card.h + 4f, 18f, accentBorder)
        drawRoundedRectFilled(shapes, card.x, card.y, card.w, card.h, 16f, GameUiPalette.SURFACE_CARD)
        shapes.end()
    }

    fun drawButtonFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        bg: Color,
        border: Color? = null,
        radius: Float = 12f,
    ) {
        if (border != null) {
            drawRoundedRectFilled(shapes, x - 1.5f, y - 1.5f, w + 3f, h + 3f, radius + 1.5f, border)
        }
        drawRoundedRectFilled(shapes, x, y, w, h, radius, bg)
    }

    fun drawButtonFilled(
        shapes: ShapeRenderer,
        rect: RectBounds,
        bg: Color,
        border: Color? = null,
        radius: Float = 12f,
    ) {
        drawButtonFilled(shapes, rect.x, rect.y, rect.w, rect.h, bg, border, radius)
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: CharSequence,
        centerX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: CharSequence,
        leftX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, leftX, centerY + layout.height * 0.5f)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: CharSequence,
        rightX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, rightX - layout.width, centerY + layout.height * 0.5f)
    }
}
