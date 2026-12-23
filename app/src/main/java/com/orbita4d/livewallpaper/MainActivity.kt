package com.orbita4d.livewallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {
    private lateinit var preview: ImageView
    private lateinit var modeBtn: Button
    private val PICK_IMAGE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("orbita_prefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#04060B"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(56, 72, 56, 72)
        }

        val title = TextView(this).apply {
            text = "Órbita 4D Pro"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Motor 4D Intenso • Cubot King Kong X 5G"
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 36)
        }

        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                620
            )
            clipToOutline = true
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(Color.parseColor("#0B101A"))
            }
        }
        loadPreviewImage()

        val galleryBtn = Button(this).apply {
            text = "Escolher outra imagem da Galeria"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                128
            ).apply { topMargin = 32 }
            setOnClickListener {
                val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
                startActivityForResult(intent, PICK_IMAGE)
            }
        }

        val resetBtn = Button(this).apply {
            text = "Usar tema padrão (Visor Dourado)"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#0F172A"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                116
            ).apply { topMargin = 20 }
            setOnClickListener {
                File(filesDir, "custom_bg.jpg").delete()
                prefs.edit().putBoolean("use_custom", false).apply()
                loadPreviewImage()
                Toast.makeText(this@MainActivity, "Visor Dourado restaurado!", Toast.LENGTH_SHORT).show()
            }
        }

        modeBtn = Button(this).apply {
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.parseColor("#38BDF8"))
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#0C192C"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                128
            ).apply { topMargin = 20 }
            setOnClickListener {
                val isRear = !prefs.getBoolean("rear_screen", false)
                prefs.edit().putBoolean("rear_screen", isRear).apply()
                updateModeText(isRear)
            }
        }
        updateModeText(prefs.getBoolean("rear_screen", false))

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
                144
            ).apply { topMargin = 36 }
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
            text = "Na tela seguinte do Android, toque em 'Definir papel de parede' e escolha Tela Inicial, Bloqueio ou Ambas."
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(preview)
        root.addView(galleryBtn)
        root.addView(resetBtn)
        root.addView(modeBtn)
        root.addView(applyBtn)
        root.addView(hint)
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun updateModeText(isRear: Boolean) {
        modeBtn.text = if (isRear) {
            "Modo de Tela: Visor Traseiro (1,85\" Cubot)"
        } else {
            "Modo de Tela: Tela Frontal Principal (Cheia)"
        }
    }

    private fun loadPreviewImage() {
        val customFile = File(filesDir, "custom_bg.jpg")
        if (customFile.exists()) {
            preview.setImageBitmap(BitmapFactory.decodeFile(customFile.absolutePath))
        } else {
            preview.setImageResource(R.drawable.wallpaper_bg)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK && data?.data != null) {
            try {
                val uri: Uri = data.data!!
                val input = contentResolver.openInputStream(uri)
                val outFile = File(filesDir, "custom_bg.jpg")
                FileOutputStream(outFile).use { out -> input?.copyTo(out) }
                getSharedPreferences("orbita_prefs", Context.MODE_PRIVATE)
                    .edit().putBoolean("use_custom", true).apply()
                loadPreviewImage()
                Toast.makeText(this, "Imagem carregada! Toque em Aplicar.", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Erro ao carregar imagem.", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
