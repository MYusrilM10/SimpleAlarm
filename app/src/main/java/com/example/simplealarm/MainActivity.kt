package com.example.simplealarm

import android.Manifest
import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var timePicker: TimePicker
    private lateinit var etMessage: EditText
    private lateinit var btnSetAlarm: Button
    private lateinit var btnCancelAlarm: Button
    private lateinit var tvStatus: TextView

    private var pendingIntent: PendingIntent? = null

    private val requestNotifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etMessage = findViewById(R.id.et_message)
        timePicker = findViewById(R.id.timePicker)
        btnSetAlarm = findViewById(R.id.btn_set_alarm)
        btnCancelAlarm = findViewById(R.id.btn_cancel_alarm)
        tvStatus = findViewById(R.id.tv_status)

        timePicker.setIs24HourView(true)

        askNotificationPermission()

        btnSetAlarm.setOnClickListener { setAlarmFromPicker() }
        btnCancelAlarm.setOnClickListener { cancelAlarm() }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setAlarmFromPicker() {
        val calendar = Calendar.getInstance()

        val hour =
            if (Build.VERSION.SDK_INT >= 23) timePicker.hour else timePicker.currentHour
        val minute =
            if (Build.VERSION.SDK_INT >= 23) timePicker.minute else timePicker.currentMinute

        val message = etMessage.text.toString().ifBlank { "Alarm Berbunyi!" }

        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java).apply {
            putExtra("PESAN", message)
        }

        pendingIntent = PendingIntent.getBroadcast(
            this,
            101,
            intent,
            if (Build.VERSION.SDK_INT >= 31)
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            else PendingIntent.FLAG_UPDATE_CURRENT
        )

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent!!
                    )
                } else {
                    // minta izin exact alarm
                    try {
                        val i = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:$packageName")
                        }
                        startActivity(i)
                    } catch (_: Exception) {}

                    // fallback AlarmClock
                    val showIntent = Intent(this, MainActivity::class.java)
                    val showPi = PendingIntent.getActivity(
                        this, 99, showIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    val alarmInfo = AlarmClockInfo(calendar.timeInMillis, showPi)
                    alarmManager.setAlarmClock(alarmInfo, pendingIntent!!)
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent!!
                )
            }

            else -> {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent!!
                )
            }
        }

        tvStatus.text = "Alarm diset pada %02d:%02d\nPesan: $message".format(hour, minute)
        Toast.makeText(this, "Alarm diset!", Toast.LENGTH_SHORT).show()
    }

    private fun cancelAlarm() {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager


        val pi = pendingIntent

        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()

            pendingIntent = null // reset state

            Toast.makeText(this, "Alarm dibatalkan!", Toast.LENGTH_SHORT).show()
            tvStatus.text = "Alarm dibatalkan"
        } else {
            Toast.makeText(this, "Tidak ada alarm yang dijadwalkan.", Toast.LENGTH_SHORT).show()
        }
    }
}
