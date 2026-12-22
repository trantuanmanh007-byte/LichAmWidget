package com.licham.widget

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.location.Geocoder
import android.location.LocationManager
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvAlmanacSolar: TextView
    private lateinit var tvAlmanacLunar: TextView
    private lateinit var tvAlmanacDayType: TextView
    private lateinit var tvAlmanacHoliday: TextView
    private lateinit var tvAlmanacProverb: TextView
    private lateinit var tvAlmanacDetails: TextView
    private lateinit var tvUpcomingHolidays: TextView

    private lateinit var tvSolarTermBadge: TextView
    private lateinit var tvSolarTermDetail: TextView
    private lateinit var tvSolarTermUpcoming: TextView

    private lateinit var switchAutoTimeSync: SwitchCompat
    private lateinit var tvTimeSyncStatus: TextView

    private lateinit var spinnerBirthYear: Spinner
    private lateinit var tvDestinyInfo: TextView
    private lateinit var tvHaircutBadge: TextView
    private lateinit var tvHaircutDetail: TextView
    private lateinit var tvHaircutUpcoming: TextView
    private var birthSpinnerInitialized = false
    private val birthYearList = (1950..2026).toList()

    private lateinit var tvStatus: TextView
    private lateinit var tvUpdateStatus: TextView
    private lateinit var btnUpdateAction: Button
    private lateinit var spinnerCity: Spinner
    private lateinit var switchTransparent: SwitchCompat
    private lateinit var switchWidgetAlmanac: SwitchCompat
    private var spinnerInitialized = false

    private val selectedDate: Calendar = Calendar.getInstance()

    private var availableRelease: ReleaseInfo? = null
    private var pendingInstallApk: File? = null
    private var isUpdating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Almanac views
        tvAlmanacSolar = findViewById(R.id.tv_almanac_solar)
        tvAlmanacLunar = findViewById(R.id.tv_almanac_lunar)
        tvAlmanacDayType = findViewById(R.id.tv_almanac_day_type)
        tvAlmanacHoliday = findViewById(R.id.tv_almanac_holiday)
        tvAlmanacProverb = findViewById(R.id.tv_almanac_proverb)
        tvAlmanacDetails = findViewById(R.id.tv_almanac_details)
        tvUpcomingHolidays = findViewById(R.id.tv_upcoming_holidays)

        // Solar Terms (Tiết Khí) views
        tvSolarTermBadge = findViewById(R.id.tv_solar_term_badge)
        tvSolarTermDetail = findViewById(R.id.tv_solar_term_detail)
        tvSolarTermUpcoming = findViewById(R.id.tv_solar_term_upcoming)

        // Auto Date/Time Sync views
        switchAutoTimeSync = findViewById(R.id.switch_auto_time_sync)
        tvTimeSyncStatus = findViewById(R.id.tv_time_sync_status)
        val btnSyncTimeNow: Button = findViewById(R.id.btn_sync_time_now)

        // Haircut & Bản Mệnh views
        spinnerBirthYear = findViewById(R.id.spinner_birth_year)
        tvDestinyInfo = findViewById(R.id.tv_destiny_info)
        tvHaircutBadge = findViewById(R.id.tv_haircut_badge)
        tvHaircutDetail = findViewById(R.id.tv_haircut_detail)
        tvHaircutUpcoming = findViewById(R.id.tv_haircut_upcoming)

        val birthLabels = birthYearList.map { y ->
            val d = LunarAlmanac.getBirthDestiny(y)
            "$y — ${d.canChi} (${d.napAm})"
        }
        val birthAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, birthLabels)
        spinnerBirthYear.adapter = birthAdapter

        val savedBirthYear = LunarAlmanac.getBirthYear(this)
        val savedBirthIdx = birthYearList.indexOf(savedBirthYear).coerceAtLeast(0)
        spinnerBirthYear.setSelection(savedBirthIdx)

        spinnerBirthYear.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!birthSpinnerInitialized) {
                    birthSpinnerInitialized = true
                    return
                }
                val chosenYear = birthYearList[position]
                LunarAlmanac.setBirthYear(this@MainActivity, chosenYear)
                renderHaircutForSelectedDate()
                renderUpcomingHaircuts()
                LichAmWidgetProvider.updateAllWidgets(this@MainActivity)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val btnPrevDay: Button = findViewById(R.id.btn_prev_day)
        val btnPickDate: Button = findViewById(R.id.btn_pick_date)
        val btnToday: Button = findViewById(R.id.btn_today)
        val btnNextDay: Button = findViewById(R.id.btn_next_day)

        btnPrevDay.setOnClickListener {
            selectedDate.add(Calendar.DAY_OF_YEAR, -1)
            renderAlmanacForSelectedDate()
        }
        btnNextDay.setOnClickListener {
            selectedDate.add(Calendar.DAY_OF_YEAR, 1)
            renderAlmanacForSelectedDate()
        }
        btnToday.setOnClickListener {
            val now = Calendar.getInstance()
            selectedDate.set(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
            )
            renderAlmanacForSelectedDate()
        }
        btnPickDate.setOnClickListener { openDatePicker() }

        // Existing status, settings & update views
        tvStatus = findViewById(R.id.tv_status)
        tvUpdateStatus = findViewById(R.id.tv_update_status)
        btnUpdateAction = findViewById(R.id.btn_update_action)
        spinnerCity = findViewById(R.id.spinner_city)
        switchTransparent = findViewById(R.id.switch_transparent)
        switchWidgetAlmanac = findViewById(R.id.switch_widget_almanac)
        val btnGps: Button = findViewById(R.id.btn_gps)
        val btnRefresh: Button = findViewById(R.id.btn_refresh)

        // Setup City Spinner
        val cityNames = WidgetPrefs.VN_CITIES.map { it.name }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cityNames)
        spinnerCity.adapter = adapter

        val savedCity = WidgetPrefs.getCityName(this)
        val savedIdx = WidgetPrefs.VN_CITIES.indexOfFirst { it.name == savedCity }
        if (savedIdx >= 0) {
            spinnerCity.setSelection(savedIdx)
        }

        spinnerCity.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!spinnerInitialized) {
                    spinnerInitialized = true
                    return
                }
                val preset = WidgetPrefs.VN_CITIES[position]
                WidgetPrefs.saveLocation(this@MainActivity, preset.name, preset.lat, preset.lon)
                refreshWeatherNow()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Transparent background toggle
        switchTransparent.isChecked = WidgetPrefs.isTransparentBg(this)
        switchTransparent.setOnCheckedChangeListener { _, isChecked ->
            WidgetPrefs.setTransparentBg(this, isChecked)
            LichAmWidgetProvider.updateAllWidgets(this)
        }

        // Show Almanac / Holiday / Proverb on Widget toggle
        switchWidgetAlmanac.isChecked = LunarAlmanac.isShowExtraOnWidget(this)
        switchWidgetAlmanac.setOnCheckedChangeListener { _, isChecked ->
            LunarAlmanac.setShowExtraOnWidget(this, isChecked)
            LichAmWidgetProvider.updateAllWidgets(this)
        }

        // Auto Date/Time Sync toggle & instant sync button
        switchAutoTimeSync.isChecked = WidgetTimeScheduler.isAutoTimeSyncEnabled(this)
        switchAutoTimeSync.setOnCheckedChangeListener { _, isChecked ->
            WidgetTimeScheduler.setAutoTimeSyncEnabled(this, isChecked)
            updateTimeSyncStatus()
            val msg = if (isChecked) {
                "Đã bật tự động cập nhật ngày giờ (00:00 & mỗi 15 phút)."
            } else {
                "Đã tắt lịch tự động cập nhật ngày giờ."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        btnSyncTimeNow.setOnClickListener {
            WidgetTimeScheduler.scheduleAll(this)
            LichAmWidgetProvider.updateAllWidgets(this)
            val now = Calendar.getInstance()
            selectedDate.set(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
            )
            renderAlmanacForSelectedDate()
            renderUpcomingHaircuts()
            renderUpcomingHolidays()
            updateStatusText()
            updateTimeSyncStatus()
            Toast.makeText(this, "Đã đồng bộ ngày giờ & làm mới widget ngay!", Toast.LENGTH_SHORT).show()
        }

        btnGps.setOnClickListener { requestGpsLocation() }
        btnRefresh.setOnClickListener { refreshWeatherNow() }

        btnUpdateAction.setOnClickListener {
            val release = availableRelease
            if (release != null) {
                startDownloadAndInstall(release)
            } else {
                checkForUpdates(manual = true)
            }
        }

        renderAlmanacForSelectedDate()
        renderUpcomingHaircuts()
        renderUpcomingHolidays()
        updateStatusText()
        WeatherUpdateWorker.schedulePeriodic(this)
        WidgetTimeScheduler.scheduleAll(this)
        updateTimeSyncStatus()
        checkForUpdates(manual = false)
    }

    override fun onResume() {
        super.onResume()
        WidgetTimeScheduler.scheduleAll(this)
        updateTimeSyncStatus()
        val apk = pendingInstallApk
        if (apk != null && apk.exists() && AppUpdater.canInstallPackages(this)) {
            pendingInstallApk = null
            AppUpdater.launchInstaller(this, apk)
        }
    }

    private fun openDatePicker() {
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selectedDate.set(year, month, dayOfMonth)
                renderAlmanacForSelectedDate()
            },
            selectedDate.get(Calendar.YEAR),
            selectedDate.get(Calendar.MONTH),
            selectedDate.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun renderAlmanacForSelectedDate() {
        val d = selectedDate.get(Calendar.DAY_OF_MONTH)
        val m = selectedDate.get(Calendar.MONTH) + 1
        val y = selectedDate.get(Calendar.YEAR)
        val dowStr = vietnameseWeekdayFull(selectedDate.get(Calendar.DAY_OF_WEEK))
        val info = LunarAlmanac.getAlmanac(d, m, y)

        tvAlmanacSolar.text = "$dowStr, %02d/%02d/%d".format(d, m, y)
        val leapTag = if (info.isLeapMonth) " (Nhuận)" else ""
        tvAlmanacLunar.text =
            "Âm lịch: %02d/%02d/%d$leapTag\nNgày ${info.dayCanChi} • Tháng ${info.monthCanChi} • Năm ${info.yearCanChi}"
                .format(info.lunarDay, info.lunarMonth, info.lunarYear)

        if (info.isHoangDao) {
            tvAlmanacDayType.text = "✦ NGÀY HOÀNG ĐẠO — ${info.dayStarName}"
            tvAlmanacDayType.setBackgroundResource(R.drawable.bg_badge_good)
            tvAlmanacDayType.setTextColor(Color.parseColor("#1B5E20"))
        } else {
            tvAlmanacDayType.text = "☾ NGÀY HẮC ĐẠO — ${info.dayStarName}"
            tvAlmanacDayType.setBackgroundResource(R.drawable.bg_badge_bad)
            tvAlmanacDayType.setTextColor(Color.parseColor("#B45309"))
        }

        val holidayParts = ArrayList<String>()
        info.lunarHoliday?.let { holidayParts.add("★ $it (Âm lịch)") }
        if (info.lunarHoliday == null && info.lunarDay == 1) {
            holidayParts.add("★ Ngày Mùng 1 (Sóc) tháng ${info.lunarMonth} ÂL")
        } else if (info.lunarHoliday == null && info.lunarDay == 15) {
            holidayParts.add("★ Ngày Rằm (Vọng) tháng ${info.lunarMonth} ÂL")
        }
        info.solarHoliday?.let { holidayParts.add("• $it (Dương lịch)") }

        if (holidayParts.isNotEmpty()) {
            tvAlmanacHoliday.visibility = View.VISIBLE
            tvAlmanacHoliday.text = holidayParts.joinToString("\n")
        } else {
            tvAlmanacHoliday.visibility = View.GONE
        }

        tvAlmanacProverb.text = "“${info.proverb}”"

        val sb = StringBuilder()
        sb.append("<b>• Đánh giá chung:</b> ${info.overallRating}<br/>")
        if (info.badDayWarnings.isNotEmpty()) {
            sb.append("<b>• <font color='#C62828'>Lưu ý ngày kỵ:</font></b> ${info.badDayWarnings.joinToString("; ")}<br/>")
        }
        sb.append("<b>• Ngũ hành ngày:</b> ${info.napAm} &nbsp;|&nbsp; <b>Tiết khí:</b> ${info.solarTerm}<br/>")
        sb.append("<b>• Giờ Hoàng Đạo:</b> ${info.hoangDaoHours}<br/>")
        sb.append("<b>• Trực ${info.trucName} (${info.trucQuality}):</b> ${info.trucDesc}<br/>")
        val saoTag = if (info.sao28Good) "Tốt" else "Xấu"
        sb.append("<b>• Sao ${info.sao28Name} ($saoTag):</b> ${info.sao28Desc}<br/>")
        sb.append("<b>• Hướng xuất hành:</b> Hỷ Thần (<b>${info.hyThanDir}</b>) • Tài Thần (<b>${info.taiThanDir}</b>)<br/>")
        sb.append("<b>• Tuổi xung khắc:</b> ${info.conflictingAges}<br/>")
        sb.append("<b>• <font color='#2E7D32'>Việc nên làm:</font></b> ${info.shouldDo}<br/>")
        sb.append("<b>• <font color='#B45309'>Việc kiêng kỵ:</font></b> ${info.shouldAvoid}")

        tvAlmanacDetails.text = HtmlCompat.fromHtml(sb.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
        renderSolarTermForSelectedDate()
        renderHaircutForSelectedDate()
    }

    private fun renderSolarTermForSelectedDate() {
        val refCal = (selectedDate.clone() as Calendar).apply {
            val now = Calendar.getInstance()
            val isSameDay = get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
            if (isSameDay) {
                timeInMillis = now.timeInMillis
            } else {
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
            }
        }
        val status = LunarAlmanac.getSolarTermStatus(refCal, upcomingLimit = 5)
        val cur = status.current
        val nxt = status.next

        if (cur.isTodayTransition) {
            tvSolarTermBadge.text = "${cur.icon} GIAO TIẾT ${cur.name.uppercase(Locale.getDefault())} (${cur.startClockText} HÔM NAY)"
            tvSolarTermBadge.setBackgroundResource(R.drawable.bg_badge_avoid)
            tvSolarTermBadge.setTextColor(Color.parseColor("#B71C1C"))
        } else {
            tvSolarTermBadge.text = "${cur.icon} TIẾT ${cur.name.uppercase(Locale.getDefault())} — ${cur.season.uppercase(Locale.getDefault())}"
            tvSolarTermBadge.setBackgroundResource(R.drawable.bg_badge_term)
            tvSolarTermBadge.setTextColor(Color.parseColor("#004D40"))
        }

        val nxtCountdown = when {
            nxt.daysUntil == 0 -> "hôm nay lúc ${nxt.startClockText}"
            nxt.daysUntil == 1 -> "ngày mai (${nxt.startTimeText})"
            else -> "còn <b>${nxt.daysUntil} ngày</b> (${nxt.startTimeText})"
        }
        val sb = StringBuilder()
        sb.append("<b>• Giờ giao tiết ${cur.name}:</b> ${cur.startTimeText} (Kinh độ ${cur.longitudeDeg}°)<br/>")
        sb.append("<b>• Đặc trưng khí hậu:</b> ${cur.meaning}<br/>")
        sb.append("<b>• Gợi ý dưỡng sinh:</b> ${cur.healthTip}<br/>")
        sb.append("<b>• Tiết khí kế tiếp:</b> <b>${nxt.icon} ${nxt.name}</b> — $nxtCountdown")
        tvSolarTermDetail.text = HtmlCompat.fromHtml(sb.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)

        val sbUp = StringBuilder()
        for ((idx, item) in status.upcoming.withIndex()) {
            if (idx > 0) sbUp.append("<br/>")
            val remain = if (item.daysUntil == 0) "hôm nay" else "còn ${item.daysUntil} ngày"
            sbUp.append("${item.icon} <b>${item.name}</b> (${item.season}) — ${item.startTimeText} — <b>$remain</b>")
        }
        tvSolarTermUpcoming.text = HtmlCompat.fromHtml(sbUp.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
    }

    private fun updateTimeSyncStatus() {
        tvTimeSyncStatus.text = WidgetTimeScheduler.formatSyncSummary(this)
    }

    private fun renderHaircutForSelectedDate() {
        val d = selectedDate.get(Calendar.DAY_OF_MONTH)
        val m = selectedDate.get(Calendar.MONTH) + 1
        val y = selectedDate.get(Calendar.YEAR)
        val birthYear = LunarAlmanac.getBirthYear(this)
        val destiny = LunarAlmanac.getBirthDestiny(birthYear)
        val advice = LunarAlmanac.getHaircutAdvice(d, m, y, birthYear)

        tvDestinyInfo.text = HtmlCompat.fromHtml(
            "<b>Bản mệnh:</b> ${destiny.canChi} (${destiny.lunarYear}) — <b>${destiny.napAm}</b> (Mệnh <b>${destiny.elementName}</b>)<br/>" +
                "<b>Hợp hành:</b> ${destiny.supportElementName} (Tương sinh), ${destiny.elementName} (Tương hợp) • <b>Hợp tuổi:</b> ${destiny.compatibleChiLabel}",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )

        tvHaircutBadge.text = advice.badgeText
        when (advice.level) {
            HaircutLevel.GREAT, HaircutLevel.GOOD -> {
                tvHaircutBadge.setBackgroundResource(R.drawable.bg_badge_good)
                tvHaircutBadge.setTextColor(Color.parseColor("#1B5E20"))
            }
            HaircutLevel.CAUTION -> {
                tvHaircutBadge.setBackgroundResource(R.drawable.bg_badge_bad)
                tvHaircutBadge.setTextColor(Color.parseColor("#B45309"))
            }
            HaircutLevel.AVOID -> {
                tvHaircutBadge.setBackgroundResource(R.drawable.bg_badge_avoid)
                tvHaircutBadge.setTextColor(Color.parseColor("#B71C1C"))
            }
        }

        val sb = StringBuilder()
        sb.append("<b>• Ngày đang xem:</b> %02d/%02d/%d (%d/%d ÂL • %s — %s)<br/>".format(
            d, m, y, advice.lunarDay, advice.lunarMonth, advice.dayCanChi, advice.dayNapAm
        ))
        sb.append("<b>• Ngũ hành bản mệnh:</b> ${advice.elementRelation}<br/>")
        sb.append("<b>• Tương hợp tuổi:</b> ${advice.chiRelation}<br/>")
        sb.append("<b>• Quan niệm dân gian:</b> ${advice.folkNote}<br/>")
        sb.append("<b>• Giờ đẹp nên cắt tóc:</b> ${advice.goodHours}")
        tvHaircutDetail.text = HtmlCompat.fromHtml(sb.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
    }

    private fun renderUpcomingHaircuts() {
        val now = Calendar.getInstance()
        val birthYear = LunarAlmanac.getBirthYear(this)
        val list = LunarAlmanac.getUpcomingGoodHaircutDays(now, birthYear, limit = 5)
        if (list.isEmpty()) {
            tvHaircutUpcoming.text = "Chưa tìm thấy ngày đẹp trong 45 ngày tới."
            return
        }
        val sb = StringBuilder()
        for ((idx, item) in list.withIndex()) {
            if (idx > 0) sb.append("<br/>")
            val icon = if (item.level == HaircutLevel.GREAT) {
                "<font color='#1B5E20'><b>★ Đại cát</b></font>"
            } else {
                "<font color='#2E7D32'><b>• Ngày tốt</b></font>"
            }
            val whenLabel = if (item.daysFromToday == 0) "Hôm nay" else "còn ${item.daysFromToday} ngày"
            val solarStr = "%02d/%02d/%d".format(item.solarDay, item.solarMonth, item.solarYear)
            sb.append("$icon — <b>$solarStr</b> (${item.lunarDay}/${item.lunarMonth} ÂL • ${item.dayCanChi}) — <b>$whenLabel</b><br/>")
            sb.append("&nbsp;&nbsp;&nbsp;${item.dayNapAm} • ${item.shortReason}")
        }
        tvHaircutUpcoming.text = HtmlCompat.fromHtml(sb.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
    }

    private fun renderUpcomingHolidays() {
        val now = Calendar.getInstance()
        val list = LunarAlmanac.getUpcomingLunarHolidays(now, limit = 6)
        if (list.isEmpty()) {
            tvUpcomingHolidays.text = "Không có dữ liệu ngày lễ."
            return
        }
        val sb = StringBuilder()
        for ((idx, item) in list.withIndex()) {
            if (idx > 0) sb.append("<br/>")
            val star = if (item.isMajor) "<font color='#C62828'>★</font>" else "<font color='#B45309'>•</font>"
            sb.append("$star <b>${item.name}</b> (${item.lunarLabel})<br/>")
            sb.append("&nbsp;&nbsp;&nbsp;Dương lịch: ${item.solarLabel} — còn <b>${item.daysLeft} ngày</b>")
        }
        tvUpcomingHolidays.text = HtmlCompat.fromHtml(sb.toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
    }

    private fun vietnameseWeekdayFull(dow: Int): String = when (dow) {
        Calendar.MONDAY -> "Thứ Hai"
        Calendar.TUESDAY -> "Thứ Ba"
        Calendar.WEDNESDAY -> "Thứ Tư"
        Calendar.THURSDAY -> "Thứ Năm"
        Calendar.FRIDAY -> "Thứ Sáu"
        Calendar.SATURDAY -> "Thứ Bảy"
        else -> "Chủ Nhật"
    }

    private fun checkForUpdates(manual: Boolean) {
        if (isUpdating) return
        val currentVer = AppUpdater.getCurrentVersionName(this)
        tvUpdateStatus.text = "Phiên bản hiện tại: v$currentVer\nĐang kiểm tra bản cập nhật mới..."
        btnUpdateAction.isEnabled = false

        Thread {
            val latest = AppUpdater.fetchLatestRelease()
            runOnUiThread {
                btnUpdateAction.isEnabled = true
                if (latest == null) {
                    availableRelease = null
                    tvUpdateStatus.text = "Phiên bản hiện tại: v$currentVer\nChưa kiểm tra được bản mới (cần kết nối mạng)."
                    btnUpdateAction.text = "Kiểm tra bản cập nhật"
                    btnUpdateAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#3E454C"))
                    if (manual) {
                        Toast.makeText(this, "Không thể kết nối GitHub để kiểm tra cập nhật.", Toast.LENGTH_SHORT).show()
                    }
                } else if (AppUpdater.isNewerVersion(latest.versionName, currentVer)) {
                    availableRelease = latest
                    tvUpdateStatus.text = "Phiên bản hiện tại: v$currentVer\nCó bản mới: v${latest.versionName} (cài đè trực tiếp, không mất widget)."
                    btnUpdateAction.text = "Tải & Cài đè v${latest.versionName} ngay"
                    btnUpdateAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#2E7D32"))
                } else {
                    availableRelease = null
                    tvUpdateStatus.text = "Phiên bản hiện tại: v$currentVer\nBạn đang dùng phiên bản mới nhất."
                    btnUpdateAction.text = "Kiểm tra bản cập nhật"
                    btnUpdateAction.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#3E454C"))
                    if (manual) {
                        Toast.makeText(this, "Bạn đang dùng bản mới nhất (v$currentVer)!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    private fun startDownloadAndInstall(release: ReleaseInfo) {
        if (isUpdating) return
        isUpdating = true
        btnUpdateAction.isEnabled = false
        btnUpdateAction.text = "Đang tải v${release.versionName}..."
        tvUpdateStatus.text = "Đang tải bản cập nhật v${release.versionName}... 0%"

        Thread {
            val apkFile = AppUpdater.downloadApk(applicationContext, release.downloadUrl) { pct ->
                runOnUiThread {
                    tvUpdateStatus.text = "Đang tải bản cập nhật v${release.versionName}... $pct%"
                }
            }
            runOnUiThread {
                isUpdating = false
                btnUpdateAction.isEnabled = true
                if (apkFile == null) {
                    tvUpdateStatus.text = "Tải bản cập nhật thất bại. Vui lòng kiểm tra mạng và thử lại."
                    btnUpdateAction.text = "Thử tải lại v${release.versionName}"
                    Toast.makeText(this, "Không tải được tệp cài đặt.", Toast.LENGTH_SHORT).show()
                } else {
                    tvUpdateStatus.text = "Đã tải xong v${release.versionName}. Đang mở trình cài đặt..."
                    btnUpdateAction.text = "Cài đặt v${release.versionName}"
                    if (!AppUpdater.canInstallPackages(this)) {
                        pendingInstallApk = apkFile
                        Toast.makeText(
                            this,
                            "Hãy bật 'Cho phép từ nguồn này' một lần duy nhất rồi bấm quay lại.",
                            Toast.LENGTH_LONG
                        ).show()
                        AppUpdater.openInstallPermissionSettings(this)
                    } else {
                        AppUpdater.launchInstaller(this, apkFile)
                    }
                }
            }
        }.start()
    }

    private fun refreshWeatherNow() {
        Toast.makeText(this, "Đang cập nhật thời tiết & widget...", Toast.LENGTH_SHORT).show()
        Thread {
            WeatherRepository.fetchAndSave(applicationContext)
            LichAmWidgetProvider.updateAllWidgets(applicationContext)
            runOnUiThread {
                updateStatusText()
                Toast.makeText(this, "Đã cập nhật widget xong!", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun requestGpsLocation() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                REQ_LOCATION
            )
            return
        }
        detectCityFromLastLocation()
    }

    @Suppress("DEPRECATION")
    private fun detectCityFromLastLocation() {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        val bestLoc = providers.mapNotNull { provider ->
            try {
                if (ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    lm.getLastKnownLocation(provider)
                } else null
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }

        if (bestLoc == null) {
            Toast.makeText(
                this,
                "Chưa lấy được tọa độ GPS gần nhất. Hãy bật Vị trí hoặc chọn tỉnh/thành thủ công.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val lat = bestLoc.latitude
        val lon = bestLoc.longitude
        Thread {
            var resolvedName = "Vị trí hiện tại"
            try {
                val geocoder = Geocoder(this, Locale("vi", "VN"))
                val list = geocoder.getFromLocation(lat, lon, 1)
                if (!list.isNullOrEmpty()) {
                    val addr = list[0]
                    resolvedName = addr.adminArea ?: addr.subAdminArea ?: addr.locality ?: resolvedName
                    resolvedName = resolvedName
                        .replace("Tỉnh ", "")
                        .replace("Thành phố ", "")
                        .trim()
                }
            } catch (_: Exception) {
            }
            WidgetPrefs.saveLocation(applicationContext, resolvedName, lat, lon)
            WeatherRepository.fetchAndSave(applicationContext)
            LichAmWidgetProvider.updateAllWidgets(applicationContext)
            runOnUiThread {
                updateStatusText()
                Toast.makeText(this, "Đã cập nhật vị trí: $resolvedName", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            detectCityFromLastLocation()
        } else {
            Toast.makeText(this, "Bạn có thể chọn tỉnh/thành ở danh sách phía trên.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateStatusText() {
        val now = Calendar.getInstance()
        val lunar = LunarCalendar.convertSolar2Lunar(
            now.get(Calendar.DAY_OF_MONTH),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.YEAR)
        )
        val city = WidgetPrefs.getCityName(this)
        val lastMs = WidgetPrefs.getLastUpdated(this)
        val lastStr = if (lastMs > 0L) {
            SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(lastMs))
        } else {
            "Chưa cập nhật"
        }
        val weather = WeatherRepository.loadCached(this)
        val wStr = if (weather != null) {
            "${weather.currentTemp}°C • ${WeatherRepository.conditionText(weather.currentCode)}"
        } else {
            "Chưa có dữ liệu"
        }
        tvStatus.text = "Hôm nay: ${lunar.badgeLabel()}\nVị trí: $city\nThời tiết: $wStr\nCập nhật lúc: $lastStr"
    }

    companion object {
        private const val REQ_LOCATION = 2001
    }
}
