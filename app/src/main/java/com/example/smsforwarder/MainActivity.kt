package com.example.smsforwarder

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val smsPermissions = arrayOf(
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.SEND_SMS
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        val msg = if (allGranted) "SMS 권한이 허용되었습니다." else "문자 수신·발신 권한이 필요합니다."
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etSources = findViewById<EditText>(R.id.etSourceNumbers)
        val etKeywords = findViewById<EditText>(R.id.etKeywords)
        val etTargets = findViewById<EditText>(R.id.etTargetNumbers)
        val switchEnabled = findViewById<SwitchCompat>(R.id.switchEnabled)
        val btnSave = findViewById<Button>(R.id.btnSave)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)

        val prefs = getSharedPreferences("sms_forward_prefs", Context.MODE_PRIVATE)
        etSources.setText(prefs.getString("source_numbers", ""))
        etKeywords.setText(prefs.getString("keywords", ""))
        etTargets.setText(prefs.getString("target_numbers", ""))
        switchEnabled.isChecked = prefs.getBoolean("enabled", false)

        updateStatusText(tvStatus, prefs)
        checkAndRequestPermissions()

        btnSave.setOnClickListener {
            val sources = etSources.text.toString().trim()
            val keywords = etKeywords.text.toString().trim()
            val targets = etTargets.text.toString().trim()

            if (targets.isEmpty()) {
                Toast.makeText(this, "전달받을 번호를 1개 이상 입력하세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (sources.isEmpty() && keywords.isEmpty()) {
                Toast.makeText(this, "발신 번호 또는 키워드 중 하나 이상 입력하세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.edit()
                .putString("source_numbers", sources)
                .putString("keywords", keywords)
                .putString("target_numbers", targets)
                .putBoolean("enabled", switchEnabled.isChecked)
                .apply()

            updateStatusText(tvStatus, prefs)
            Toast.makeText(this, "설정이 저장되었습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateStatusText(tvStatus: TextView, prefs: android.content.SharedPreferences) {
        val enabled = prefs.getBoolean("enabled", false)
        val sourceCount = countItems(prefs.getString("source_numbers", "") ?: "")
        val keywordCount = countItems(prefs.getString("keywords", "") ?: "")
        val targetCount = countItems(prefs.getString("target_numbers", "") ?: "")

        val stateText = if (enabled) "작동 중" else "중지됨"
        val sourceDesc = if (sourceCount == 0) "전체 번호" else "${sourceCount}개 번호"
        val keywordDesc = if (keywordCount == 0) "전체 문자" else "${keywordCount}개 키워드"

        tvStatus.text = "현재 상태: $stateText\n조건: $sourceDesc / $keywordDesc\n전달 대상: ${targetCount}명"
    }

    private fun countItems(raw: String): Int {
        return raw.split(",", "\n").map { it.trim() }.count { it.isNotEmpty() }
    }

    private fun checkAndRequestPermissions() {
        val missing = smsPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
