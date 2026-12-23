package com.orbita4d.livewallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#04060B"))
            setPadding(64, 96, 64, 80)
        }

        val title = TextView(this).apply {
            text = "Órbita 4D"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Visor Dourado · Cubot King Kong X 5G (120 Hz)"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 48)
        }

        val preview = ImageView(this).apply {
            setImageResource(R.drawable.wallpaper_bg)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            clipToOutline = true
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(Color.parseColor("#0B101A"))
            }
        }

        val applyBtn = Button(this).apply {
            text = "Aplicar papel de parede 4D"
            isAllCaps = false
            textSize = 16f
            setTextColor(Color.parseColor("#04060B"))
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.parseColor("#F59E0B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                148
            ).apply {
                topMargin = 48
            }
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(
                        WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, Orbita4DWallpaperService::class.java)
                    )
                }
                startActivity(intent)
            }
        }

        val hint = TextView(this).apply {
            text = "Incline o celular para sentir a profundidade 4D com estrelas em movimento."
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(preview)
        root.addView(applyBtn)
        root.addView(hint)
        setContentView(root)
    }
}
