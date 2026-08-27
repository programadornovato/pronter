package com.example.pronter

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    // Rango del control de tamaño de letra: de 16sp a 96sp.
    private val minFontSize = 16

    private lateinit var prefs: SharedPreferences
    private lateinit var editText: EditText
    private lateinit var fontSpinner: Spinner
    private lateinit var sizeSeekBar: SeekBar
    private lateinit var sizeValueText: TextView

    // Selector de archivos nativo, filtrado a texto plano. Al elegir un
    // archivo se vuelca su contenido en el EditField "editScript".
    private val importFileLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) importTextFrom(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        prefs = getSharedPreferences("prompter_prefs", MODE_PRIVATE)

        editText = findViewById(R.id.editScript)
        fontSpinner = findViewById(R.id.spinnerFont)
        sizeSeekBar = findViewById(R.id.seekSize)
        sizeValueText = findViewById(R.id.textSizeValue)
        val startButton = findViewById<Button>(R.id.buttonStart)
        val importButton = findViewById<Button>(R.id.buttonImport)

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, FontCatalog.names)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        fontSpinner.adapter = adapter

        // Restaurar lo último usado.
        editText.setText(prefs.getString("text", ""))
        fontSpinner.setSelection(prefs.getInt("fontIndex", 0).coerceIn(0, FontCatalog.names.size - 1))

        sizeSeekBar.max = 80 // 0..80 -> 16sp..96sp
        val savedSize = prefs.getInt("fontSize", 32)
        sizeSeekBar.progress = (savedSize - minFontSize).coerceIn(0, sizeSeekBar.max)
        sizeValueText.text = getString(R.string.font_size_format, savedSize)

        sizeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                sizeValueText.text = getString(R.string.font_size_format, progress + minFontSize)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        importButton.setOnClickListener {
            // "text/plain" limita el selector a archivos .txt.
            importFileLauncher.launch("text/plain")
        }

        startButton.setOnClickListener {
            val text = editText.text.toString()
            val fontIndex = fontSpinner.selectedItemPosition
            val fontSize = sizeSeekBar.progress + minFontSize

            prefs.edit()
                .putString("text", text)
                .putInt("fontIndex", fontIndex)
                .putInt("fontSize", fontSize)
                .apply()

            val intent = Intent(this, TeleprompterActivity::class.java).apply {
                putExtra(TeleprompterActivity.EXTRA_TEXT, text)
                putExtra(TeleprompterActivity.EXTRA_FONT_INDEX, fontIndex)
                putExtra(TeleprompterActivity.EXTRA_FONT_SIZE, fontSize)
            }
            startActivity(intent)
        }
    }

    /**
     * Lee el contenido completo del archivo elegido (UTF-8) y lo carga en
     * "editScript". Si el archivo no se puede leer, avisa con un Toast.
     * Si ya hay texto escrito, pide confirmación antes de sobrescribir.
     */
    private fun importTextFrom(uri: Uri) {
        val content = try {
            contentResolver.openInputStream(uri)?.use { input ->
                input.reader(Charsets.UTF_8).readText()
            }
        } catch (e: Exception) {
            null
        }

        if (content == null) {
            Toast.makeText(this, R.string.import_error, Toast.LENGTH_LONG).show()
            return
        }

        if (editText.text.isNullOrBlank()) {
            editText.setText(content)
        } else {
            AlertDialog.Builder(this)
                .setTitle(R.string.import_replace_title)
                .setMessage(R.string.import_replace_message)
                .setPositiveButton(R.string.import_replace_confirm) { _, _ ->
                    editText.setText(content)
                }
                .setNegativeButton(R.string.import_replace_cancel, null)
                .show()
        }
    }
}
