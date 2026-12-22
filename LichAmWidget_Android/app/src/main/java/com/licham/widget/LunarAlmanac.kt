package com.licham.widget

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class LunarPoint(
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeap: Boolean,
    val jd: Int
)

data class UpcomingHoliday(
    val name: String,
    val lunarLabel: String,
    val solarLabel: String,
    val daysLeft: Int,
    val isMajor: Boolean
)

data class DayAlmanac(
    val solarDay: Int,
    val solarMonth: Int,
    val solarYear: Int,
    val lunarDay: Int,
    val lunarMonth: Int,
    val lunarYear: Int,
    val isLeapMonth: Boolean,
    val dayCanChi: String,
    val monthCanChi: String,
    val yearCanChi: String,
    val napAm: String,
    val solarTerm: String,
    val isHoangDao: Boolean,
    val dayStarName: String,
    val trucName: String,
    val trucQuality: String,
    val trucDesc: String,
    val sao28Name: String,
    val sao28Good: Boolean,
    val sao28Desc: String,
    val hoangDaoHours: String,
    val hyThanDir: String,
    val taiThanDir: String,
    val conflictingAges: String,
    val badDayWarnings: List<String>,
    val overallRating: String,
    val shouldDo: String,
    val shouldAvoid: String,
    val lunarHoliday: String?,
    val solarHoliday: String?,
    val proverb: String
) {
    fun primaryHolidayLabel(): String? {
        return lunarHoliday ?: solarHoliday
    }

    fun isNotableLunarDay(): Boolean {
        return lunarHoliday != null || lunarDay == 1 || lunarDay == 15
    }
}

enum class HaircutLevel {
    GREAT, GOOD, CAUTION, AVOID
}

data class BirthDestiny(
    val lunarYear: Int,
    val canChi: String,
    val napAm: String,
    val elementIdx: Int,
    val elementName: String,
    val chiIdx: Int,
    val supportElementName: String,
    val compatibleChiLabel: String
)

data class HaircutAdvice(
    val solarDay: Int,
    val solarMonth: Int,
    val solarYear: Int,
    val lunarDay: Int,
    val lunarMonth: Int,
    val dayCanChi: String,
    val dayNapAm: String,
    val level: HaircutLevel,
    val score: Int,
    val badgeText: String,
    val folkNote: String,
    val elementRelation: String,
    val chiRelation: String,
    val goodHours: String,
    val shortReason: String,
    val daysFromToday: Int = 0
)

data class SolarTermDetail(
    val index: Int,
    val name: String,
    val season: String,
    val icon: String,
    val longitudeDeg: Int,
    val startTimeMillis: Long,
    val startTimeText: String,
    val startClockText: String,
    val startDateShort: String,
    val meaning: String,
    val healthTip: String,
    val daysUntil: Int,
    val isTodayTransition: Boolean
)

data class SolarTermStatus(
    val current: SolarTermDetail,
    val next: SolarTermDetail,
    val upcoming: List<SolarTermDetail>
)

object LunarAlmanac {

    private const val PREF_NAME = "lich_am_almanac_prefs"
    private const val KEY_SHOW_EXTRA_ON_WIDGET = "show_extra_on_widget"

    fun isShowExtraOnWidget(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_EXTRA_ON_WIDGET, true)
    }

    fun setShowExtraOnWidget(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_EXTRA_ON_WIDGET, enabled)
            .apply()
    }

    private val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    private val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    private val HOUR_RANGES = arrayOf(
        "Tý (23-1h)", "Sửu (1-3h)", "Dần (3-5h)", "Mão (5-7h)",
        "Thìn (7-9h)", "Tỵ (9-11h)", "Ngọ (11-13h)", "Mùi (13-15h)",
        "Thân (15-17h)", "Dậu (17-19h)", "Tuất (19-21h)", "Hợi (21-23h)"
    )

    // 12 Thần Sát Hoàng Đạo / Hắc Đạo theo Chi ngày & tháng Âm lịch
    private val STAR12_NAMES = arrayOf(
        "Thanh Long", "Minh Đường", "Thiên Hình", "Chu Tước",
        "Kim Quỹ", "Kim Đường", "Bạch Hổ", "Ngọc Đường",
        "Thiên Lao", "Nguyên Vũ", "Tư Mệnh", "Câu Trận"
    )
    private val HOANG_DAO_SET = setOf(0, 1, 4, 5, 7, 10)

    // 6 Giờ Hoàng Đạo theo Chi ngày (dayChi % 6)
    private val HOANG_DAO_HOURS_BY_CHI6 = arrayOf(
        intArrayOf(0, 1, 3, 6, 8, 9),   // Tý, Ngọ
        intArrayOf(2, 3, 5, 8, 10, 11), // Sửu, Mùi
        intArrayOf(0, 1, 4, 5, 7, 10),  // Dần, Thân
        intArrayOf(0, 2, 3, 6, 7, 9),   // Mão, Dậu
        intArrayOf(2, 4, 5, 8, 9, 11),  // Thìn, Tuất
        intArrayOf(1, 4, 6, 7, 10, 11)  // Tỵ, Hợi
    )

    // 12 Trực Kiến Trừ (name, quality, short desc, shouldDo, shouldAvoid)
    private data class TrucInfo(
        val name: String,
        val quality: String,
        val desc: String,
        val goodFor: String,
        val badFor: String
    )

    private val TRUC_LIST = arrayOf(
        TrucInfo("Kiến", "Trung bình", "Khởi đầu thuận lợi cho xuất hành, trồng cây", "Xuất hành, nhậm chức, ký kết nhỏ, gieo trồng", "Động thổ, đào giếng, chôn cất"),
        TrucInfo("Trừ", "Tốt", "Tẩy trừ điều xấu, tốt cho chữa bệnh, dọn dẹp", "Chữa bệnh, dọn dẹp nhà cửa, giải hạn, cắt may", "Khai trương lớn, cưới hỏi, xuất tiền lớn"),
        TrucInfo("Mãn", "Tốt", "Đầy đủ viên mãn, tốt cho cầu tài và lễ nghi", "Cúng tế, cầu phúc, mở kho, giao dịch, cưới hỏi", "Động thổ, kiện tụng, nhậm chức"),
        TrucInfo("Bình", "Trung bình", "Bình hòa ổn định, hợp việc sửa sang đường sá", "Tu sửa nhà cửa, làm đường, giao tế nhẹ nhàng", "Khai trương lớn, khởi công đại sự"),
        TrucInfo("Định", "Tốt", "Vững bền định ổn, rất tốt cho cưới hỏi, ký kết", "Cưới hỏi, ký hợp đồng, nhập học, giao dịch", "Kiện tụng, đi xa dài ngày, chữa bệnh nặng"),
        TrucInfo("Chấp", "Tốt", "Nắm giữ bền chặt, hợp khởi công và xây dựng", "Khởi công, xây dựng, trồng trọt, tuyển dụng", "Xuất hành đi xa, chuyển nhà, mở kho chi lớn"),
        TrucInfo("Phá", "Xấu", "Dễ đổ vỡ, chỉ hợp phá dỡ công trình cũ", "Phá dỡ nhà cũ, chữa bệnh, dọn bỏ đồ hư hỏng", "Cưới hỏi, khai trương, ký kết, xuất hành"),
        TrucInfo("Nguy", "Xấu", "Tiềm ẩn trắc trở, nên thận trọng trong mọi việc", "Cúng tế cầu an, làm việc nội bộ ổn định", "Leo cao, đi sông biển, khởi công, cưới hỏi"),
        TrucInfo("Thành", "Rất tốt", "Thành tựu vẹn toàn, đại cát cho mọi việc lớn", "Khai trương, cưới hỏi, nhập trạch, ký kết, xuất hành", "Kiện tụng, tranh chấp"),
        TrucInfo("Thu", "Trung bình", "Thu hoạch gom góp, hợp thu nợ và nhập kho", "Thu hoạch, nhập kho, đòi nợ, ký nhận hàng", "Chôn cất, khởi công mới, xuất hành xa"),
        TrucInfo("Khai", "Rất tốt", "Mở mang hanh thông, rất tốt cho khởi sự", "Khai trương, xuất hành, động thổ, cưới hỏi, nhậm chức", "An táng, phá dỡ"),
        TrucInfo("Bế", "Xấu", "Khép kín bế tắc, hợp đắp đê vá tường, nghỉ ngơi", "Đắp tường, tu sửa nhỏ, thu dọn, nghỉ ngơi", "Khai trương, cưới hỏi, xuất hành, động thổ")
    )

    // 28 Sao Nhị Thập Bát Tú (name, isGood, short description)
    private data class Sao28Info(val name: String, val isGood: Boolean, val desc: String)

    private val SAO28_LIST = arrayOf(
        Sao28Info("Giác (Mộc)", true, "Cát tinh — tốt cho cưới hỏi, xuất hành, thi cử"),
        Sao28Info("Cang (Kim)", false, "Hung tinh — kỵ cưới hỏi, động thổ, đi thuyền"),
        Sao28Info("Đê (Thổ)", false, "Hung tinh — tránh khởi công, cưới gả, xuất hành xa"),
        Sao28Info("Phòng (Nhật)", true, "Đại cát — rất tốt cho xây dựng, cưới hỏi, chuyển nhà"),
        Sao28Info("Tâm (Nguyệt)", false, "Hung tinh — tránh khởi sự lớn, dễ sinh tranh cãi"),
        Sao28Info("Vĩ (Hỏa)", true, "Cát tinh — vượng tài lộc, hợp cưới hỏi, xây dựng"),
        Sao28Info("Cơ (Thủy)", true, "Cát tinh — tốt cho tu sửa, khai trương, giao dịch"),
        Sao28Info("Đẩu (Mộc)", true, "Cát tinh — hợp xây dựng, cắt may, giao dịch"),
        Sao28Info("Ngưu (Kim)", false, "Hung tinh — kỵ cưới hỏi, xây nhà, chuyển chỗ ở"),
        Sao28Info("Nữ (Thổ)", false, "Hung tinh — tránh cưới hỏi, tranh chấp, khởi công"),
        Sao28Info("Hư (Nhật)", false, "Hung tinh — không thuận cho xây dựng, khai trương"),
        Sao28Info("Nguy (Nguyệt)", false, "Hung tinh — thận trọng khi đi xa, làm việc trên cao"),
        Sao28Info("Thất (Hỏa)", true, "Đại cát — rất tốt cho khởi công, cưới hỏi, nhập trạch"),
        Sao28Info("Bích (Thủy)", true, "Đại cát — vượng kinh doanh, cưới hỏi, xây dựng"),
        Sao28Info("Khuê (Mộc)", false, "Bình hung — tránh khởi công, đào đất, kiện tụng"),
        Sao28Info("Lâu (Kim)", true, "Cát tinh — hợp cưới hỏi, tu sửa, xây cất"),
        Sao28Info("Vị (Thổ)", true, "Cát tinh — thuận lợi cho khởi công, cưới hỏi, xuất hành"),
        Sao28Info("Mão (Nhật)", false, "Hung tinh — tránh mở cửa hàng, cưới hỏi, xây cất"),
        Sao28Info("Tất (Nguyệt)", true, "Đại cát — tốt cho khai trương, cưới hỏi, xây dựng"),
        Sao28Info("Chủy (Hỏa)", false, "Hung tinh — kỵ khởi công, sửa nhà, kiện tụng"),
        Sao28Info("Sâm (Thủy)", true, "Cát tinh — hợp thi cử, xây dựng, nhậm chức"),
        Sao28Info("Tỉnh (Mộc)", true, "Cát tinh — tốt cho xây dựng, cầu tài, gieo trồng"),
        Sao28Info("Quỷ (Kim)", false, "Hung tinh — kỵ cưới hỏi, khai trương, xuất hành"),
        Sao28Info("Liễu (Thổ)", false, "Hung tinh — tránh xây dựng, cưới hỏi, mở hàng"),
        Sao28Info("Tinh (Nhật)", false, "Bình hung — chỉ hợp làm việc nhỏ, tránh cưới hỏi"),
        Sao28Info("Trương (Nguyệt)", true, "Đại cát — rất tốt cho cưới hỏi, khai trương, ký kết"),
        Sao28Info("Dực (Hỏa)", false, "Hung tinh — tránh cưới gả, làm nhà, xuất hành xa"),
        Sao28Info("Chẩn (Thủy)", true, "Cát tinh — tốt cho xuất hành, cưới hỏi, nhập trạch")
    )

    // 30 Ngũ Hành Nạp Âm (60 Hoa Giáp chia 2)
    private val NAP_AM_30 = arrayOf(
        "Hải Trung Kim", "Lư Trung Hỏa", "Đại Lâm Mộc", "Lộ Bàng Thổ", "Kiếm Phong Kim",
        "Sơn Đầu Hỏa", "Giản Hạ Thủy", "Thành Đầu Thổ", "Bạch Lạp Kim", "Dương Liễu Mộc",
        "Tuyền Trung Thủy", "Ốc Thượng Thổ", "Tích Lịch Hỏa", "Tùng Bách Mộc", "Trường Lưu Thủy",
        "Sa Trung Kim", "Sơn Hạ Hỏa", "Bình Địa Mộc", "Bích Thượng Thổ", "Kim Bạch Kim",
        "Phú Đăng Hỏa", "Thiên Hà Thủy", "Đại Trạch Thổ", "Thoa Xuyến Kim", "Tang Đố Mộc",
        "Đại Khê Thủy", "Sa Trung Thổ", "Thiên Thượng Hỏa", "Thạch Lựu Mộc", "Đại Hải Thủy"
    )

    // 24 Tiết Khí (tính theo kinh độ Mặt Trời mỗi 15° kể từ 0° Xuân Phân)
    private val SOLAR_TERMS = arrayOf(
        "Xuân Phân", "Thanh Minh", "Cốc Vũ", "Lập Hạ", "Tiểu Mãn", "Mang Chủng",
        "Hạ Chí", "Tiểu Thử", "Đại Thử", "Lập Thu", "Xử Thử", "Bạch Lộ",
        "Thu Phân", "Hàn Lộ", "Sương Giáng", "Lập Đông", "Tiểu Tuyết", "Đại Tuyết",
        "Đông Chí", "Tiểu Hàn", "Đại Hàn", "Lập Xuân", "Vũ Thủy", "Kinh Trập"
    )

    // Hướng xuất hành theo Thiên Can ngày (0..9)
    private val HY_THAN = arrayOf(
        "Đông Bắc", "Tây Bắc", "Tây Nam", "Chính Nam", "Đông Nam",
        "Đông Bắc", "Tây Bắc", "Tây Nam", "Chính Nam", "Đông Nam"
    )
    private val TAI_THAN = arrayOf(
        "Đông Nam", "Đông Nam", "Chính Đông", "Chính Đông", "Chính Bắc",
        "Chính Nam", "Tây Nam", "Tây Nam", "Chính Tây", "Tây Bắc"
    )

    // Ngày Sát Chủ (Chi ngày theo tháng Âm lịch 1..12)
    private val SAT_CHU_CHI = intArrayOf(5, 0, 7, 3, 8, 10, 1, 11, 6, 9, 2, 4)
    // Ngày Thọ Tử (Chi ngày theo tháng Âm lịch 1..12)
    private val THO_TU_CHI = intArrayOf(10, 4, 11, 5, 0, 6, 1, 7, 2, 8, 3, 9)

    private val TAM_NUONG_DAYS = setOf(3, 7, 13, 18, 22, 27)
    private val NGUYET_KY_DAYS = setOf(5, 14, 23)

    // 72 câu ngạn ngữ, tục ngữ, danh ngôn ý nghĩa đổi mỗi ngày
    private val PROVERBS = arrayOf(
        "Có công mài sắt, có ngày nên kim.",
        "Đi một ngày đàng, học một sàng khôn.",
        "Lửa thử vàng, gian nan thử sức.",
        "Tâm an thì vạn sự an, lòng tĩnh thì trăm việc thuận.",
        "Thất bại là mẹ thành công, kiên trì là chìa khóa mở lối.",
        "Một cây làm chẳng nên non, ba cây chụm lại nên hòn núi cao.",
        "Uống nước nhớ nguồn, ăn quả nhớ kẻ trồng cây.",
        "Chậm mà chắc còn hơn nhanh mà ẩu.",
        "Học ăn, học nói, học gói, học mở.",
        "Gieo nhân nào gặt quả nấy, làm việc thiện ắt gặp phúc lành.",
        "Đường đi khó không khó vì ngăn sông cách núi, mà khó vì lòng người ngại núi e sông.",
        "Biết người biết ta, trăm trận trăm thắng.",
        "Thuận vợ thuận chồng, tát biển Đông cũng cạn.",
        "Ở hiền gặp lành, tích đức cho đời sau thêm bền vững.",
        "Lời nói chẳng mất tiền mua, lựa lời mà nói cho vừa lòng nhau.",
        "Một điều nhịn là chín điều lành.",
        "Nước chảy đá mòn, việc lớn bắt đầu từ bước nhỏ mỗi ngày.",
        "Muốn đi nhanh hãy đi một mình, muốn đi xa hãy đi cùng nhau.",
        "Đói cho sạch, rách cho thơm.",
        "Thương người như thể thương thân.",
        "Tốt gỗ hơn tốt nước sơn.",
        "Kiến tha lâu cũng đầy tổ.",
        "Không thầy đố mày làm nên, học thầy không tày học bạn.",
        "Gần mực thì đen, gần đèn thì rạng.",
        "Cái khó ló cái khôn, càng thử thách càng trưởng thành.",
        "Sức khỏe là vốn quý nhất, giữ thân khỏe để tâm luôn sáng.",
        "Giữ chữ tín hơn giữ vàng, mất chữ tín là mất tất cả.",
        "Người biết đủ là người giàu có nhất.",
        "Hôm nay cố gắng thêm một chút, ngày mai bớt đi một phần âu lo.",
        "Mỗi ngày mới là một trang giấy trắng để viết tiếp điều tốt đẹp.",
        "Nói ít làm nhiều, lấy kết quả thay cho lời hứa.",
        "Sông sâu tĩnh lặng, lúa chín cúi đầu.",
        "Khiêm tốn là thước đo của người hiểu biết.",
        "Cây ngay không sợ chết đứng.",
        "Bình tĩnh trước sóng gió mới nhìn rõ bến bờ.",
        "Hạnh phúc không ở đích đến, mà ở từng bước đi bình an.",
        "Chọn bạn mà chơi, chọn nơi mà ở.",
        "Thời gian là tài sản công bằng nhất, hãy dùng cho điều xứng đáng.",
        "Việc hôm nay chớ để ngày mai.",
        "Đức năng thắng số, lòng ngay thẳng tự khắc hóa giải gian nan.",
        "Càng đi nhiều càng thấy mình nhỏ bé, càng học nhiều càng thấy mình cần khiêm nhường.",
        "Một nụ cười bằng mười thang thuốc bổ.",
        "Tích tiểu thành đại, góp gió thành bão.",
        "Trăm nghe không bằng một thấy, trăm thấy không bằng một lần tự làm.",
        "Dục tốc bất đạt, việc lớn cần bền gan vững chí.",
        "Khéo ăn thì no, khéo co thì ấm.",
        "An cư rồi mới lạc nghiệp.",
        "Gia hòa vạn sự hưng.",
        "Mưu sự tại nhân, thành sự tại thiên — cứ làm hết sức mình trước đã.",
        "Đừng đợi hoàn hảo mới bắt đầu, hãy bắt đầu để trở nên tốt hơn.",
        "Vàng thật không sợ lửa, người ngay không ngại thử thách.",
        "Biết lắng nghe là khởi đầu của sự khôn ngoan.",
        "Thắng không kiêu, bại không nản.",
        "Của bền tại người, phúc bền tại tâm.",
        "Làm việc bằng cả tấm lòng, thành quả sẽ tự tìm đến.",
        "Sáng gieo hạt chăm chỉ, tối gặt mùa bình yên.",
        "Nhẫn một chút sóng yên gió lặng, lùi một bước biển rộng trời cao.",
        "Giàu vì bạn, sang vì vợ, vững vì chính đôi tay mình.",
        "Sống chân thành chẳng lo đường hẹp.",
        "Ánh nắng luôn trở lại sau những ngày mưa giông.",
        "Đặt tâm vào việc nhỏ, việc lớn tự khắc thành.",
        "Người kiên nhẫn luôn đến đích sớm hơn kẻ nóng vội.",
        "Cảm ơn quá khứ đã rèn giũa, trân trọng hiện tại để vững bước tương lai.",
        "Đôi tay khéo léo kết hợp cái đầu tỉnh táo tạo nên giá trị bền lâu.",
        "Mỗi sáng thức dậy bình an đã là một món quà quý.",
        "Chữ tâm kia mới bằng ba chữ tài.",
        "Trời không phụ lòng người có chí.",
        "Đừng so sánh mình với người khác, hãy tốt hơn chính mình của hôm qua.",
        "Làm chủ cảm xúc là làm chủ vận mệnh.",
        "Cho đi sự tử tế sẽ nhận lại bình an.",
        "Bão lớn đến đâu rồi cũng tan, chỉ người vững tâm là còn đứng vững.",
        "Kỷ luật tạo nên tự do, đều đặn tạo nên kỳ tích."
    )

    // ============================================================
    // HỒ NGỌC ĐỨC ASTRONOMICAL SOLAR -> LUNAR (UTC+7)
    // ============================================================
    fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        var jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161) {
            jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
        }
        return jd
    }

    private fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 = c1 + 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltaT = if (t < -11) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltaT
    }

    private fun sunLongitudeRad(jdn: Double): Double {
        val t = (jdn - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
        var l = (l0 + dl) * dr
        l -= PI * 2.0 * floor(l / (PI * 2.0))
        return l
    }

    private fun getSunLongitudeSector(dayNumber: Int, tz: Double = 7.0): Int {
        return floor(sunLongitudeRad(dayNumber - 0.5 - tz / 24.0) / PI * 6.0).toInt()
    }

    private fun getSolarTermIndex(dayNumber: Int, tz: Double = 7.0): Int {
        val deg = sunLongitudeRad(dayNumber - 0.5 - tz / 24.0) * 180.0 / PI
        return (floor(deg / 15.0).toInt() % 24 + 24) % 24
    }

    private fun getNewMoonDay(k: Int, tz: Double = 7.0): Int {
        return floor(newMoon(k) + 0.5 + tz / 24.0).toInt()
    }

    private fun getLunarMonth11(yy: Int, tz: Double = 7.0): Int {
        val off = jdFromDate(31, 12, yy) - 2415021
        val k = floor(off / 29.530588853).toInt()
        var nm = getNewMoonDay(k, tz)
        if (getSunLongitudeSector(nm, tz) >= 9) {
            nm = getNewMoonDay(k - 1, tz)
        }
        return nm
    }

    private fun getLeapMonthOffset(a11: Int, tz: Double = 7.0): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var last: Int
        var i = 1
        var arc = getSunLongitudeSector(getNewMoonDay(k + i, tz), tz)
        do {
            last = arc
            i++
            arc = getSunLongitudeSector(getNewMoonDay(k + i, tz), tz)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun getLunarPoint(dd: Int, mm: Int, yy: Int, tz: Double = 7.0): LunarPoint {
        val dayNum = jdFromDate(dd, mm, yy)
        val k = floor((dayNum - 2415021.076998695) / 29.530588853).toInt()
        var monthStart = getNewMoonDay(k + 1, tz)
        if (monthStart > dayNum) {
            monthStart = getNewMoonDay(k, tz)
        }
        var a11 = getLunarMonth11(yy, tz)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, tz)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, tz)
        }
        val lunarDay = dayNum - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapOff = getLeapMonthOffset(a11, tz)
            if (diff >= leapOff) {
                lunarMonth = diff + 10
                if (diff == leapOff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) lunarMonth -= 12
        if (lunarMonth >= 11 && diff < 4) lunarYear -= 1
        return LunarPoint(lunarDay, lunarMonth, lunarYear, lunarLeap, dayNum)
    }

    private fun lunarPointFromJd(jd: Int): LunarPoint {
        val cal = calendarFromJd(jd)
        return getLunarPoint(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    private fun calendarFromJd(jd: Int): Calendar {
        val b: Int
        val c: Int
        if (jd > 2299160) {
            val a = jd + 32044
            b = (4 * a + 3) / 146097
            c = a - (b * 146097) / 4
        } else {
            b = 0
            c = jd + 32082
        }
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = b * 100 + d - 4800 + m / 10
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
    }

    // ============================================================
    // NGÀY LỄ ÂM LỊCH & DƯƠNG LỊCH VIỆT NAM
    // ============================================================
    fun getLunarHoliday(day: Int, month: Int, isLeap: Boolean, jd: Int): String? {
        if (isLeap) return null
        // Kiểm tra Giao Thừa (ngày cuối tháng Chạp: 29 hoặc 30 Tết)
        if (month == 12 && day >= 29) {
            val tomorrow = lunarPointFromJd(jd + 1)
            if (tomorrow.day == 1 && tomorrow.month == 1) {
                return "Đêm Giao Thừa (Tất Niên)"
            }
        }
        return when (month * 100 + day) {
            101 -> "Tết Nguyên Đán (Mùng 1 Tết)"
            102 -> "Mùng 2 Tết Nguyên Đán"
            103 -> "Mùng 3 Tết Nguyên Đán"
            110 -> "Ngày vía Thần Tài"
            115 -> "Tết Nguyên Tiêu (Rằm tháng Giêng)"
            303 -> "Tết Hàn Thực"
            310 -> "Giỗ Tổ Hùng Vương"
            415 -> "Đại lễ Phật Đản"
            505 -> "Tết Đoan Ngọ"
            707 -> "Lễ Thất Tịch"
            715 -> "Lễ Vu Lan (Rằm tháng Bảy)"
            815 -> "Tết Trung Thu"
            909 -> "Tết Trùng Cửu"
            1010 -> "Tết Trùng Thập (Cơm mới)"
            1015 -> "Tết Hạ Nguyên (Rằm tháng Mười)"
            1223 -> "Tiễn Ông Công Ông Táo"
            else -> null
        }
    }

    fun getMajorSolarHoliday(day: Int, month: Int): String? {
        return when (month * 100 + day) {
            101 -> "Tết Dương Lịch"
            214 -> "Lễ Tình Nhân (Valentine)"
            308 -> "Quốc tế Phụ nữ 8/3"
            430 -> "Giải phóng miền Nam 30/4"
            501 -> "Quốc tế Lao động 1/5"
            601 -> "Quốc tế Thiếu nhi 1/6"
            902 -> "Quốc khánh 2/9"
            1020 -> "Ngày Phụ nữ Việt Nam 20/10"
            1120 -> "Ngày Nhà giáo Việt Nam 20/11"
            1225 -> "Lễ Giáng Sinh"
            else -> null
        }
    }

    fun isLunarSpecialDay(dd: Int, mm: Int, yy: Int): Boolean {
        val lp = getLunarPoint(dd, mm, yy)
        if (lp.day == 1 || lp.day == 15) return true
        return getLunarHoliday(lp.day, lp.month, lp.isLeap, lp.jd) != null
    }

    fun getUpcomingLunarHolidays(fromCal: Calendar, limit: Int = 5): List<UpcomingHoliday> {
        val result = ArrayList<UpcomingHoliday>(limit)
        val startJd = jdFromDate(
            fromCal.get(Calendar.DAY_OF_MONTH),
            fromCal.get(Calendar.MONTH) + 1,
            fromCal.get(Calendar.YEAR)
        )
        // Quét 365 ngày tới tìm lễ Âm lịch (ưu tiên lễ lớn; vẫn thêm Mùng 1 / Rằm gần nhất)
        var addedSocOrVong = 0
        for (offset in 1..365) {
            val jd = startJd + offset
            val c = calendarFromJd(jd)
            val sd = c.get(Calendar.DAY_OF_MONTH)
            val sm = c.get(Calendar.MONTH) + 1
            val sy = c.get(Calendar.YEAR)
            val lp = getLunarPoint(sd, sm, sy)
            val majorName = getLunarHoliday(lp.day, lp.month, lp.isLeap, jd)
            if (majorName != null) {
                val monthSuffix = if (lp.isLeap) "N" else ""
                result.add(
                    UpcomingHoliday(
                        name = majorName,
                        lunarLabel = "${lp.day}/${lp.month}$monthSuffix ÂL",
                        solarLabel = "%02d/%02d/%d".format(sd, sm, sy),
                        daysLeft = offset,
                        isMajor = true
                    )
                )
            } else if (!lp.isLeap && (lp.day == 1 || lp.day == 15) && addedSocOrVong < 2 && offset <= 32) {
                addedSocOrVong++
                val label = if (lp.day == 1) "Mùng 1 tháng ${lp.month} ÂL" else "Rằm tháng ${lp.month} ÂL"
                result.add(
                    UpcomingHoliday(
                        name = label,
                        lunarLabel = "${lp.day}/${lp.month} ÂL",
                        solarLabel = "%02d/%02d/%d".format(sd, sm, sy),
                        daysLeft = offset,
                        isMajor = false
                    )
                )
            }
            if (result.size >= limit) break
        }
        return result
    }

    // ============================================================
    // TÍNH TOÁN NGÀY TỐT XẤU ĐẦY ĐỦ (LỊCH VẠN NIÊN)
    // ============================================================
    fun getAlmanac(dd: Int, mm: Int, yy: Int): DayAlmanac {
        val lp = getLunarPoint(dd, mm, yy)
        val jd = lp.jd

        val dayCanIdx = (jd + 9) % 10
        val dayChiIdx = (jd + 1) % 12
        val monthCanIdx = (lp.year * 12 + lp.month + 3) % 10
        val monthChiIdx = (lp.month + 1) % 12
        val yearCanIdx = (lp.year + 6) % 10
        val yearChiIdx = (lp.year + 8) % 12

        val dayCanChi = "${CAN[dayCanIdx]} ${CHI[dayChiIdx]}"
        val monthCanChi = "${CAN[monthCanIdx]} ${CHI[monthChiIdx]}"
        val yearCanChi = "${CAN[yearCanIdx]} ${CHI[yearChiIdx]}"

        val sexagenaryIdx = ((jd + 49) % 60 + 60) % 60
        val napAm = NAP_AM_30[sexagenaryIdx / 2]
        val solarTerm = SOLAR_TERMS[getSolarTermIndex(jd)]

        // Hoàng Đạo / Hắc Đạo
        val startChi = ((lp.month - 1) % 6) * 2
        val star12Idx = (dayChiIdx - startChi + 12) % 12
        val isHoangDao = star12Idx in HOANG_DAO_SET
        val dayStarName = STAR12_NAMES[star12Idx]

        // 12 Trực Kiến Trừ
        val trucIdx = (dayChiIdx - monthChiIdx + 12) % 12
        val truc = TRUC_LIST[trucIdx]

        // 28 Sao Nhị Thập Bát Tú
        val saoIdx = ((jd + 4) % 28 + 28) % 28
        val sao28 = SAO28_LIST[saoIdx]

        // 6 Giờ Hoàng Đạo
        val hdHours = HOANG_DAO_HOURS_BY_CHI6[dayChiIdx % 6].joinToString(", ") { HOUR_RANGES[it] }

        // Hướng xuất hành
        val hyThan = HY_THAN[dayCanIdx]
        val taiThan = TAI_THAN[dayCanIdx]

        // Tuổi xung khắc (Lục Xung + Can khắc)
        val oppChi = (dayChiIdx + 6) % 12
        val clashCan1 = (dayCanIdx + 6) % 10
        val clashCan2 = (dayCanIdx + 4) % 10
        val conflictingAges = "${CAN[clashCan1]} ${CHI[oppChi]}, ${CAN[clashCan2]} ${CHI[oppChi]}, ${CAN[clashCan1]} ${CHI[dayChiIdx]}"

        // Các ngày đại kỵ dân gian
        val warnings = ArrayList<String>()
        if (lp.day in TAM_NUONG_DAYS) {
            warnings.add("Tam Nương (mùng ${lp.day} ÂL — kỵ khởi sự lớn)")
        }
        if (lp.day in NGUYET_KY_DAYS) {
            warnings.add("Nguyệt Kỵ (ngày ${lp.day} ÂL — kỵ xuất hành, buôn bán lớn)")
        }
        if (dayChiIdx == SAT_CHU_CHI[(lp.month - 1).coerceIn(0, 11)]) {
            warnings.add("Ngày Sát Chủ tháng ${lp.month} ÂL")
        }
        if (dayChiIdx == THO_TU_CHI[(lp.month - 1).coerceIn(0, 11)]) {
            warnings.add("Ngày Thọ Tử (tránh đại sự)")
        }

        // Đánh giá tổng quan kết hợp Hoàng Đạo + Trực + Sao 28 + Ngày kỵ
        var score = 0
        if (isHoangDao) score += 2 else score -= 1
        when (truc.quality) {
            "Rất tốt" -> score += 2
            "Tốt" -> score += 1
            "Xấu" -> score -= 2
        }
        if (sao28.isGood) score += 1 else score -= 1
        score -= warnings.size * 2

        val overallRating = when {
            score >= 4 -> "Đại Cát — Rất tốt cho công việc quan trọng"
            score >= 2 -> "Ngày Tốt — Thuận lợi cho nhiều dự định"
            score >= 0 -> "Trung Bình — Hợp việc thường ngày, chọn giờ Hoàng Đạo"
            else -> "Nên Thận Trọng — Hạn chế khởi sự lớn, giữ tâm bình an"
        }

        // Tổng hợp việc nên làm & kiêng kỵ
        val shouldDo = buildString {
            append(truc.goodFor)
            if (isHoangDao && warnings.isEmpty() && !truc.goodFor.contains("xuất hành", ignoreCase = true)) {
                append(", cầu an, gặp gỡ đối tác")
            }
        }
        val shouldAvoid = buildString {
            append(truc.badFor)
            if (warnings.isNotEmpty()) {
                append("; tránh cưới hỏi, khai trương, động thổ lớn do phạm ")
                append(warnings.joinToString(", ") { it.substringBefore(" (") })
            }
        }

        val lunarHoliday = getLunarHoliday(lp.day, lp.month, lp.isLeap, jd)
        val solarHoliday = getMajorSolarHoliday(dd, mm)
        val proverb = PROVERBS[((jd % PROVERBS.size) + PROVERBS.size) % PROVERBS.size]

        return DayAlmanac(
            solarDay = dd,
            solarMonth = mm,
            solarYear = yy,
            lunarDay = lp.day,
            lunarMonth = lp.month,
            lunarYear = lp.year,
            isLeapMonth = lp.isLeap,
            dayCanChi = dayCanChi,
            monthCanChi = monthCanChi,
            yearCanChi = yearCanChi,
            napAm = napAm,
            solarTerm = solarTerm,
            isHoangDao = isHoangDao,
            dayStarName = dayStarName,
            trucName = truc.name,
            trucQuality = truc.quality,
            trucDesc = truc.desc,
            sao28Name = sao28.name,
            sao28Good = sao28.isGood,
            sao28Desc = sao28.desc,
            hoangDaoHours = hdHours,
            hyThanDir = hyThan,
            taiThanDir = taiThan,
            conflictingAges = conflictingAges,
            badDayWarnings = warnings,
            overallRating = overallRating,
            shouldDo = shouldDo,
            shouldAvoid = shouldAvoid,
            lunarHoliday = lunarHoliday,
            solarHoliday = solarHoliday,
            proverb = proverb
        )
    }

    fun getWidgetSummaryLine(almanac: DayAlmanac, nowCal: Calendar): String {
        val dayType = if (almanac.isHoangDao) "☀ Hoàng Đạo" else "☾ Hắc Đạo"
        val holiday = almanac.lunarHoliday
        if (holiday != null) {
            return "★ $holiday • $dayType"
        }
        if (almanac.lunarDay == 1) {
            return "★ Mùng 1 Thg ${almanac.lunarMonth} ÂL • $dayType • Trực ${almanac.trucName}"
        }
        if (almanac.lunarDay == 15) {
            return "★ Rằm Thg ${almanac.lunarMonth} ÂL • $dayType • Trực ${almanac.trucName}"
        }
        val next = getUpcomingLunarHolidays(nowCal, limit = 1).firstOrNull()
        return if (next != null) {
            val shortName = next.name.substringBefore(" (")
            "$dayType • Trực ${almanac.trucName} • $shortName (${next.daysLeft}ng)"
        } else {
            "$dayType (${almanac.dayStarName}) • Trực ${almanac.trucName}"
        }
    }

    fun getWidgetTitleLine(almanac: DayAlmanac): String {
        val dayType = if (almanac.isHoangDao) {
            "☀ HOÀNG ĐẠO (${almanac.dayStarName})"
        } else {
            "☾ HẮC ĐẠO (${almanac.dayStarName})"
        }
        val saoShort = almanac.sao28Name.substringBefore(" (")
        val saoTag = if (almanac.sao28Good) "Tốt" else "Xấu"
        val holiday = almanac.lunarHoliday
        return when {
            holiday != null -> "★ $holiday • $dayType"
            almanac.lunarDay == 1 -> "★ Mùng 1 Thg ${almanac.lunarMonth} ÂL • $dayType • Trực ${almanac.trucName}"
            almanac.lunarDay == 15 -> "★ Rằm Thg ${almanac.lunarMonth} ÂL • $dayType • Trực ${almanac.trucName}"
            else -> "$dayType • Trực ${almanac.trucName} • Sao $saoShort ($saoTag)"
        }
    }

    fun getWidgetMetaLine(almanac: DayAlmanac, nowCal: Calendar): String {
        val clashFirst = almanac.conflictingAges.substringBefore(",").trim()
        return "Ngày ${almanac.dayCanChi} (${almanac.napAm}) • Hỷ: ${almanac.hyThanDir}, Tài: ${almanac.taiThanDir} • Xung: $clashFirst"
    }

    fun getWidgetHoursLine(almanac: DayAlmanac): String {
        val compact = almanac.hoangDaoHours
            .replace("h)", ")")
            .replace(" (", "(")
        return "Giờ tốt: $compact"
    }

    fun getWidgetAdviceLine(almanac: DayAlmanac): String {
        val goodShort = almanac.shouldDo.split(",")
            .take(3)
            .joinToString(",") { it.trim() }
        val badShort = almanac.shouldAvoid.substringBefore(";")
            .split(",")
            .take(2)
            .joinToString(",") { it.trim() }
        return if (almanac.badDayWarnings.isNotEmpty()) {
            val warnNames = almanac.badDayWarnings.joinToString(", ") { it.substringBefore(" (") }
            "⚠ Kỵ $warnNames • Nên: $goodShort • Tránh: $badShort"
        } else {
            "Nên: $goodShort • Kỵ: $badShort"
        }
    }

    private const val KEY_BIRTH_YEAR = "user_lunar_birth_year"
    const val DEFAULT_BIRTH_YEAR = 1990

    fun getBirthYear(context: Context): Int {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_BIRTH_YEAR, DEFAULT_BIRTH_YEAR)
    }

    fun setBirthYear(context: Context, year: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BIRTH_YEAR, year.coerceIn(1930, 2030))
            .apply()
    }

    // 0=Kim, 1=Mộc, 2=Thủy, 3=Hỏa, 4=Thổ
    private val ELEMENT_NAMES = arrayOf("Kim", "Mộc", "Thủy", "Hỏa", "Thổ")
    // Hành A sinh hành B: Kim(0)->Thủy(2), Thủy(2)->Mộc(1), Mộc(1)->Hỏa(3), Hỏa(3)->Thổ(4), Thổ(4)->Kim(0)
    private val ELEMENT_SINH = intArrayOf(2, 3, 1, 4, 0)
    // Hành nào sinh ra mình: Kim<-Thổ(4), Mộc<-Thủy(2), Thủy<-Kim(0), Hỏa<-Mộc(1), Thổ<-Hỏa(3)
    private val ELEMENT_SUPPORTED_BY = intArrayOf(4, 2, 0, 1, 3)
    // Hành A khắc hành B: Kim(0)->Mộc(1), Mộc(1)->Thổ(4), Thủy(2)->Hỏa(3), Hỏa(3)->Kim(0), Thổ(4)->Thủy(2)
    private val ELEMENT_KHAC = intArrayOf(1, 4, 3, 0, 2)

    private val LUC_HOP_CHI = intArrayOf(1, 0, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2)
    private val TUONG_HAI_CHI = intArrayOf(7, 6, 5, 4, 3, 2, 1, 0, 11, 10, 9, 8)
    private val TU_HINH_SET = setOf(4, 6, 9, 11) // Thìn, Ngọ, Dậu, Hợi

    private data class FolkHaircutDay(val score: Int, val note: String)

    private fun getFolkHaircutDay(lunarDay: Int): FolkHaircutDay {
        return when (lunarDay) {
            1 -> FolkHaircutDay(-2, "Mùng 1 đầu tháng — dân gian kiêng cắt tóc tránh hao tài lộc")
            2 -> FolkHaircutDay(-1, "Mùng 2 — dễ gặp chuyện tranh cãi, bực dọc nhỏ")
            3 -> FolkHaircutDay(2, "Mùng 3 — đắc tài lộc, gặp nhiều may mắn")
            4 -> FolkHaircutDay(2, "Mùng 4 — phú quý, tinh thần tươi tắn")
            5 -> FolkHaircutDay(-2, "Mùng 5 — phạm ngày Nguyệt Kỵ, dân gian khuyên tránh")
            6 -> FolkHaircutDay(1, "Mùng 6 — diện mạo tươi sáng, dễ gặp tin vui")
            7 -> FolkHaircutDay(-2, "Mùng 7 — phạm Tam Nương, dễ gặp phiền muộn")
            8 -> FolkHaircutDay(2, "Mùng 8 — trường thọ, sức khỏe dồi dào")
            9 -> FolkHaircutDay(2, "Mùng 9 — hanh thông, dễ gặp quý nhân phù trợ")
            10 -> FolkHaircutDay(2, "Mùng 10 — vạn sự thuận lợi, tinh thần phấn chấn")
            11 -> FolkHaircutDay(2, "Mùng 11 — trí tuệ minh mẫn, công việc hanh thông")
            12 -> FolkHaircutDay(-1, "Mùng 12 — dễ mệt mỏi, nên cân nhắc ngày khác")
            13 -> FolkHaircutDay(1, "Mùng 13 — tinh thần sảng khoái (lưu ý Tam Nương với đại sự)")
            14 -> FolkHaircutDay(-2, "Ngày 14 — phạm ngày Nguyệt Kỵ, nên tránh")
            15 -> FolkHaircutDay(-2, "Ngày Rằm (15 ÂL) — dân gian Việt kiêng cắt tóc")
            16 -> FolkHaircutDay(-1, "Ngày 16 — dễ sinh bất an, nên chọn ngày khác")
            17 -> FolkHaircutDay(1, "Ngày 17 — bình an, công việc ổn định")
            18 -> FolkHaircutDay(-1, "Ngày 18 — dễ hao tài nhỏ, phạm Tam Nương")
            19 -> FolkHaircutDay(2, "Ngày 19 — thêm phúc thọ, tinh thần nhẹ nhõm")
            20 -> FolkHaircutDay(1, "Ngày 20 — thuận lợi chỉnh trang diện mạo")
            21 -> FolkHaircutDay(-1, "Ngày 21 — dễ gặp việc không như ý")
            22 -> FolkHaircutDay(0, "Ngày 22 — bình thường, nên chọn giờ Hoàng Đạo")
            23 -> FolkHaircutDay(-2, "Ngày 23 — phạm Nguyệt Kỵ, nên tránh")
            24 -> FolkHaircutDay(1, "Ngày 24 — công việc hanh thông, gặp điều lành")
            25 -> FolkHaircutDay(2, "Ngày 25 — tăng vượng khí, đầu óc sáng suốt")
            26 -> FolkHaircutDay(2, "Ngày 26 — đại cát, đón nhiều tin vui")
            27 -> FolkHaircutDay(1, "Ngày 27 — tâm trạng vui vẻ (tránh việc lớn Tam Nương)")
            28 -> FolkHaircutDay(1, "Ngày 28 — dễ có duyên gặp gỡ tốt đẹp")
            29 -> FolkHaircutDay(-2, "Ngày 29 cuối tháng — dân gian kiêng cắt tóc")
            else -> FolkHaircutDay(-2, "Ngày 30 cuối tháng — dân gian kiêng cắt tóc")
        }
    }

    private fun elementIndexFromNapAm(napAm: String): Int {
        for (i in ELEMENT_NAMES.indices) {
            if (napAm.endsWith(ELEMENT_NAMES[i])) return i
        }
        return 4
    }

    private fun isTamHop(chiA: Int, chiB: Int): Boolean {
        return chiA != chiB && (chiA % 4 == chiB % 4)
    }

    fun getBirthDestiny(birthYear: Int): BirthDestiny {
        val canIdx = ((birthYear + 6) % 10 + 10) % 10
        val chiIdx = ((birthYear + 8) % 12 + 12) % 12
        val sexaIdx = ((birthYear - 4) % 60 + 60) % 60
        val napAm = NAP_AM_30[sexaIdx / 2]
        val elemIdx = elementIndexFromNapAm(napAm)
        val supportIdx = ELEMENT_SUPPORTED_BY[elemIdx]

        val lucHopChi = LUC_HOP_CHI[chiIdx]
        val tamHop1 = (chiIdx + 4) % 12
        val tamHop2 = (chiIdx + 8) % 12
        val compatLabel = "${CHI[lucHopChi]} (Lục Hợp), ${CHI[tamHop1]} & ${CHI[tamHop2]} (Tam Hợp)"

        return BirthDestiny(
            lunarYear = birthYear,
            canChi = "${CAN[canIdx]} ${CHI[chiIdx]}",
            napAm = napAm,
            elementIdx = elemIdx,
            elementName = ELEMENT_NAMES[elemIdx],
            chiIdx = chiIdx,
            supportElementName = ELEMENT_NAMES[supportIdx],
            compatibleChiLabel = compatLabel
        )
    }

    fun getHaircutAdvice(dd: Int, mm: Int, yy: Int, birthYear: Int, daysOffset: Int = 0): HaircutAdvice {
        val almanac = getAlmanac(dd, mm, yy)
        val destiny = getBirthDestiny(birthYear)
        val lp = getLunarPoint(dd, mm, yy)
        val jd = lp.jd

        val dayChiIdx = (jd + 1) % 12
        val dayElemIdx = elementIndexFromNapAm(almanac.napAm)
        val dayElemName = ELEMENT_NAMES[dayElemIdx]

        val folk = getFolkHaircutDay(lp.day)

        // 1. Ngũ hành ngày vs Bản mệnh
        val elemScore: Int
        val elemRel: String
        when {
            ELEMENT_SINH[dayElemIdx] == destiny.elementIdx -> {
                elemScore = 2
                elemRel = "Rất hợp bản mệnh ($dayElemName tương sinh ${destiny.elementName})"
            }
            dayElemIdx == destiny.elementIdx -> {
                elemScore = 1
                elemRel = "Hợp bản mệnh (cùng hành ${destiny.elementName})"
            }
            ELEMENT_KHAC[dayElemIdx] == destiny.elementIdx -> {
                elemScore = -2
                elemRel = "Khắc bản mệnh ($dayElemName khắc ${destiny.elementName})"
            }
            ELEMENT_KHAC[destiny.elementIdx] == dayElemIdx -> {
                elemScore = -1
                elemRel = "Hơi hao khí (${destiny.elementName} khắc $dayElemName)"
            }
            else -> {
                elemScore = 0
                elemRel = "Bình hòa (${destiny.elementName} sinh $dayElemName)"
            }
        }

        // 2. Địa Chi ngày vs Tuổi
        val chiScore: Int
        val chiRel: String
        val oppChi = (destiny.chiIdx + 6) % 12
        when {
            dayChiIdx == oppChi -> {
                chiScore = -3
                chiRel = "Xung tuổi (${CHI[dayChiIdx]} lục xung ${CHI[destiny.chiIdx]})"
            }
            LUC_HOP_CHI[dayChiIdx] == destiny.chiIdx -> {
                chiScore = 2
                chiRel = "Rất hợp tuổi (${CHI[dayChiIdx]} Lục Hợp ${CHI[destiny.chiIdx]})"
            }
            isTamHop(dayChiIdx, destiny.chiIdx) -> {
                chiScore = 2
                chiRel = "Hợp tuổi (${CHI[dayChiIdx]} Tam Hợp ${CHI[destiny.chiIdx]})"
            }
            TUONG_HAI_CHI[dayChiIdx] == destiny.chiIdx -> {
                chiScore = -1
                chiRel = "Tương Hại (${CHI[dayChiIdx]} hại ${CHI[destiny.chiIdx]})"
            }
            dayChiIdx == destiny.chiIdx && dayChiIdx in TU_HINH_SET -> {
                chiScore = -1
                chiRel = "Tự Hình (${CHI[dayChiIdx]} - ${CHI[destiny.chiIdx]})"
            }
            else -> {
                chiScore = 0
                chiRel = "Bình hòa với tuổi ${destiny.canChi}"
            }
        }

        // 3. Hoàng Đạo, Trực & ngày đại kỵ
        val isSatOrTho = dayChiIdx == SAT_CHU_CHI[(lp.month - 1).coerceIn(0, 11)] ||
            dayChiIdx == THO_TU_CHI[(lp.month - 1).coerceIn(0, 11)]
        val trucBonus = when (almanac.trucName) {
            "Trừ", "Thành", "Khai" -> 1
            "Phá", "Bế" -> -1
            else -> 0
        }
        val hdBonus = if (almanac.isHoangDao) 1 else 0
        val badPenalty = if (isSatOrTho) -2 else 0

        val totalScore = folk.score + elemScore + chiScore + hdBonus + trucBonus + badPenalty

        val isStrictFolkAvoid = lp.day in setOf(1, 5, 14, 15, 23, 29, 30)
        val isTamNuong = lp.day in TAM_NUONG_DAYS

        val level = when {
            isStrictFolkAvoid || chiScore <= -3 || isSatOrTho -> HaircutLevel.AVOID
            elemScore <= -2 -> if (totalScore < 0) HaircutLevel.AVOID else HaircutLevel.CAUTION
            totalScore >= 4 && !isTamNuong && chiScore >= 0 -> HaircutLevel.GREAT
            totalScore >= 2 && chiScore >= 0 -> HaircutLevel.GOOD
            totalScore >= 0 -> HaircutLevel.CAUTION
            else -> HaircutLevel.AVOID
        }

        val badgeText = when (level) {
            HaircutLevel.GREAT -> "✂ ĐẠI CÁT — RẤT HỢP CẮT TÓC"
            HaircutLevel.GOOD -> "✂ NGÀY TỐT — NÊN CẮT TÓC"
            HaircutLevel.CAUTION -> "✂ TRUNG BÌNH — CÂN NHẮC"
            HaircutLevel.AVOID -> "✖ NÊN TRÁNH CẮT TÓC"
        }

        val shortReason = buildString {
            if (elemScore >= 2) append("$dayElemName sinh ${destiny.elementName}")
            else if (elemScore == 1) append("Hợp hành ${destiny.elementName}")
            else if (elemScore <= -2) append("$dayElemName khắc ${destiny.elementName}")

            if (chiScore >= 2) {
                if (isNotEmpty()) append(", ")
                append(if (LUC_HOP_CHI[dayChiIdx] == destiny.chiIdx) "Lục Hợp" else "Tam Hợp")
            } else if (chiScore <= -3) {
                if (isNotEmpty()) append(", ")
                append("Xung tuổi")
            }

            if (almanac.isHoangDao) {
                if (isNotEmpty()) append(", ")
                append("Hoàng Đạo")
            }
            if (almanac.trucName == "Trừ") {
                if (isNotEmpty()) append(", ")
                append("Trực Trừ")
            }
            if (isEmpty()) {
                append(if (folk.score > 0) "Ngày Âm đẹp" else "Ngày bình thường")
            }
        }

        return HaircutAdvice(
            solarDay = dd,
            solarMonth = mm,
            solarYear = yy,
            lunarDay = lp.day,
            lunarMonth = lp.month,
            dayCanChi = almanac.dayCanChi,
            dayNapAm = almanac.napAm,
            level = level,
            score = totalScore,
            badgeText = badgeText,
            folkNote = folk.note,
            elementRelation = elemRel,
            chiRelation = chiRel,
            goodHours = almanac.hoangDaoHours,
            shortReason = shortReason,
            daysFromToday = daysOffset
        )
    }

    fun getUpcomingGoodHaircutDays(fromCal: Calendar, birthYear: Int, limit: Int = 5): List<HaircutAdvice> {
        val result = ArrayList<HaircutAdvice>(limit)
        val startJd = jdFromDate(
            fromCal.get(Calendar.DAY_OF_MONTH),
            fromCal.get(Calendar.MONTH) + 1,
            fromCal.get(Calendar.YEAR)
        )
        for (offset in 0..45) {
            val c = calendarFromJd(startJd + offset)
            val advice = getHaircutAdvice(
                c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.MONTH) + 1,
                c.get(Calendar.YEAR),
                birthYear,
                daysOffset = offset
            )
            if (advice.level == HaircutLevel.GREAT || advice.level == HaircutLevel.GOOD) {
                result.add(advice)
                if (result.size >= limit) break
            }
        }
        return result
    }

    fun getWidgetHaircutLine(nowCal: Calendar, birthYear: Int): Pair<String, HaircutLevel> {
        val destiny = getBirthDestiny(birthYear)
        val today = getHaircutAdvice(
            nowCal.get(Calendar.DAY_OF_MONTH),
            nowCal.get(Calendar.MONTH) + 1,
            nowCal.get(Calendar.YEAR),
            birthYear,
            daysOffset = 0
        )
        val label = "${destiny.canChi} • ${destiny.elementName}"
        return when (today.level) {
            HaircutLevel.GREAT -> Pair(
                "✂ Cắt tóc ($label): Rất tốt hôm nay (${today.shortReason})",
                HaircutLevel.GREAT
            )
            HaircutLevel.GOOD -> Pair(
                "✂ Cắt tóc ($label): Tốt hôm nay (${today.shortReason})",
                HaircutLevel.GOOD
            )
            else -> {
                val nextGood = getUpcomingGoodHaircutDays(nowCal, birthYear, limit = 1).firstOrNull()
                val statusWord = if (today.level == HaircutLevel.AVOID) "Nên tránh" else "Cân nhắc"
                val nextStr = if (nextGood != null) {
                    val dateStr = "%02d/%02d".format(nextGood.solarDay, nextGood.solarMonth)
                    val tag = if (nextGood.level == HaircutLevel.GREAT) "Đại cát" else "Tốt"
                    " • $tag: $dateStr (${nextGood.daysFromToday}ng)"
                } else {
                    ""
                }
                Pair("✂ Cắt tóc ($label): $statusWord$nextStr", today.level)
            }
        }
    }

    // ============================================================
    // 24 TIẾT KHÍ CHI TIẾT & TÍNH GIỜ GIAO TIẾT CHÍNH XÁC (UTC+7)
    // ============================================================
    private data class SolarTermMeta(
        val name: String,
        val season: String,
        val icon: String,
        val meaning: String,
        val healthTip: String
    )

    private val SOLAR_TERM_DETAILS = arrayOf(
        SolarTermMeta("Xuân Phân", "Mùa Xuân", "🌱", "Ngày và đêm dài bằng nhau, dương khí hài hòa giữa mùa xuân", "Cân bằng sinh hoạt, tránh đồ quá lạnh hoặc quá cay nóng"),
        SolarTermMeta("Thanh Minh", "Mùa Xuân", "🌿", "Trời quang đãng mát mẻ, mùa tảo mộ tri ân tổ tiên", "Đi bộ ngoài trời hít thở không khí trong lành, ăn thanh đạm"),
        SolarTermMeta("Cốc Vũ", "Mùa Xuân", "🌧", "Mưa xuân tưới mát giúp lúa mạ và cây trồng nảy nở", "Giữ khô ráo tránh ẩm thấp, uống trà ấm giúp kiện tỳ"),
        SolarTermMeta("Lập Hạ", "Mùa Hè", "☀", "Chính thức bước sang mùa hè, nhiệt độ tăng rõ rệt", "Ngủ trưa ngắn dưỡng tâm, tăng rau xanh và trái cây mát"),
        SolarTermMeta("Tiểu Mãn", "Mùa Hè", "🌾", "Hạt lúa bắt đầu căng mẩy, mưa đầu hạ xuất hiện nhiều", "Bổ sung nước đều đặn, tránh ăn đồ nhiều dầu mỡ gây nóng"),
        SolarTermMeta("Mang Chủng", "Mùa Hè", "🌾", "Mùa thu hoạch lúa chiêm và gieo cấy vụ mới bận rộn", "Giữ lịch ngủ ổn định, tránh làm việc quá sức giữa trưa nắng"),
        SolarTermMeta("Hạ Chí", "Mùa Hè", "☀", "Ngày dài nhất và đêm ngắn nhất trong năm, dương khí cực thịnh", "Chống nắng kỹ, ăn canh mát dễ tiêu, không tắm nước quá lạnh khi đổ mồ hôi"),
        SolarTermMeta("Tiểu Thử", "Mùa Hè", "🌡", "Nắng nóng bắt đầu gay gắt nhưng chưa tới đỉnh điểm", "Bù điện giải khi hoạt động nhiều, giữ phòng thông thoáng"),
        SolarTermMeta("Đại Thử", "Mùa Hè", "🔥", "Giai đoạn nóng ẩm đỉnh điểm nhất trong năm", "Hạn chế ra nắng khung 11h-15h, uống nước mát vừa phải"),
        SolarTermMeta("Lập Thu", "Mùa Thu", "🍂", "Chuyển giao sang mùa thu, sáng sớm và đêm dịu mát dần", "Ngủ sớm hơn mùa hè, giữ ấm cổ họng khi gió giao mùa"),
        SolarTermMeta("Xử Thử", "Mùa Thu", "🍂", "Cái nóng oi bức mùa hè dần chấm dứt, trời hanh nhẹ", "Uống đủ nước ấm, ăn lê hoặc mật ong dưỡng phổi"),
        SolarTermMeta("Bạch Lộ", "Mùa Thu", "💧", "Sương trắng đọng sớm, chênh lệch nhiệt ngày đêm rõ rệt", "Đắp chăn mỏng ban đêm, tránh để gió lạnh thổi trực tiếp"),
        SolarTermMeta("Thu Phân", "Mùa Thu", "🍁", "Ngày đêm bằng nhau giữa mùa thu, khí hậu mát mẻ dễ chịu", "Tập thể dục đều đặn, ăn uống điều độ giữ ẩm cơ thể"),
        SolarTermMeta("Hàn Lộ", "Mùa Thu", "🍁", "Sương lạnh hơn, trời thu chuyển se lạnh rõ về đêm", "Giữ ấm bàn chân và cổ, tránh ăn đồ sống lạnh vào buổi tối"),
        SolarTermMeta("Sương Giáng", "Mùa Thu", "🌫", "Tiết cuối thu, sương xuống dày và gió mùa bắt đầu về", "Bổ sung thực phẩm ấm bụng, chú ý giữ ấm khi đi làm sớm"),
        SolarTermMeta("Lập Đông", "Mùa Đông", "❄", "Chính thức sang mùa đông, âm khí thịnh, vạn vật thu tàng", "Ngủ sớm dậy muộn hơn chút, ăn đồ ấm nóng tăng sức đề kháng"),
        SolarTermMeta("Tiểu Tuyết", "Mùa Đông", "❄", "Trời chuyển lạnh khô, gió bắc tăng cường rõ rệt", "Giữ ấm ngực và lưng, phơi nắng sớm giúp tinh thần tỉnh táo"),
        SolarTermMeta("Đại Tuyết", "Mùa Đông", "❄", "Cái rét sâu hơn, thích hợp bồi bổ cơ thể mùa lạnh", "Uống nước ấm, ăn canh nóng, tránh tắm khuya"),
        SolarTermMeta("Đông Chí", "Mùa Đông", "❄", "Đêm dài nhất và ngày ngắn nhất năm; dương khí bắt đầu sinh trở lại", "Giữ ấm kỹ khi ra ngoài sớm/tối, ăn đồ bổ dưỡng ấm áp"),
        SolarTermMeta("Tiểu Hàn", "Mùa Đông", "🧊", "Giai đoạn rét đậm, thường là một trong những tiết lạnh nhất năm", "Khởi động kỹ trước khi vận động, giữ ấm tai, cổ và bàn chân"),
        SolarTermMeta("Đại Hàn", "Mùa Đông", "🧊", "Tiết cuối cùng trong 24 tiết khí, rét sâu trước khi lập xuân", "Dưỡng sức chuẩn bị đón năm mới, tránh thay đổi nhiệt độ đột ngột"),
        SolarTermMeta("Lập Xuân", "Mùa Xuân", "🌸", "Khởi đầu chu kỳ mùa xuân mới, vạn vật hồi sinh", "Mở đầu kế hoạch mới, giữ tinh thần thư thái và tránh nóng giận"),
        SolarTermMeta("Vũ Thủy", "Mùa Xuân", "🌧", "Mưa xuân ẩm nhẹ, khí trời ấm dần lên từng ngày", "Chú ý chống nồm ẩm, ăn thực phẩm dễ tiêu và giữ ấm nhẹ"),
        SolarTermMeta("Kinh Trập", "Mùa Xuân", "⚡", "Tiếng sấm đầu xuân đánh thức côn trùng và chồi non", "Vận động nhẹ buổi sáng giúp khí huyết lưu thông, tránh thức khuya")
    )

    private fun apparentSunLongitudeDeg(jdnUtc: Double): Double {
        // Bù ΔT (~69 giây) và hiệu chỉnh quang sai + chương động (Meeus)
        val jdnTd = jdnUtc + 69.0 / 86400.0
        val t = (jdnTd - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        val dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m) +
            (0.019993 - 0.000101 * t) * sin(dr * 2.0 * m) +
            0.000290 * sin(dr * 3.0 * m)
        val omega = 125.04 - 1934.136 * t
        val appLong = (l0 + dl) - 0.00569 - 0.00478 * sin(dr * omega)
        var res = appLong % 360.0
        if (res < 0.0) res += 360.0
        return res
    }

    private fun angleDiffDeg(a: Double, target: Double): Double {
        var d = (a - target) % 360.0
        if (d < 0.0) d += 360.0
        if (d > 180.0) d -= 360.0
        return d
    }

    private fun findExactSolarTermMillis(approxJdnUtc: Double, termIdx: Int): Long {
        val targetDeg = ((termIdx % 24 + 24) % 24) * 15.0
        var j = approxJdnUtc
        for (i in 0 until 8) {
            val diff = angleDiffDeg(apparentSunLongitudeDeg(j), targetDeg)
            j -= diff / 0.985647
        }
        return ((j - 2440587.5) * 86400_000.0).toLong()
    }

    fun getSolarTermStatus(refCal: Calendar, upcomingLimit: Int = 5): SolarTermStatus {
        val tzVn = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val refMillis = refCal.timeInMillis
        val jNow = refMillis / 86400_000.0 + 2440587.5
        val degNow = apparentSunLongitudeDeg(jNow)
        val curIdx = (floor(degNow / 15.0).toInt() % 24 + 24) % 24

        val refVn = Calendar.getInstance(tzVn).apply { timeInMillis = refMillis }
        val refDayStartJd = jdFromDate(
            refVn.get(Calendar.DAY_OF_MONTH),
            refVn.get(Calendar.MONTH) + 1,
            refVn.get(Calendar.YEAR)
        )

        val fmtFull = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US).apply { timeZone = tzVn }
        val fmtClock = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tzVn }
        val fmtShort = SimpleDateFormat("dd/MM", Locale.US).apply { timeZone = tzVn }

        fun buildDetail(idx: Int, exactMs: Long): SolarTermDetail {
            val meta = SOLAR_TERM_DETAILS[idx]
            val termVn = Calendar.getInstance(tzVn).apply { timeInMillis = exactMs }
            val termJd = jdFromDate(
                termVn.get(Calendar.DAY_OF_MONTH),
                termVn.get(Calendar.MONTH) + 1,
                termVn.get(Calendar.YEAR)
            )
            val daysUntil = termJd - refDayStartJd
            val dt = Date(exactMs)
            return SolarTermDetail(
                index = idx,
                name = meta.name,
                season = meta.season,
                icon = meta.icon,
                longitudeDeg = idx * 15,
                startTimeMillis = exactMs,
                startTimeText = fmtFull.format(dt),
                startClockText = fmtClock.format(dt),
                startDateShort = fmtShort.format(dt),
                meaning = meta.meaning,
                healthTip = meta.healthTip,
                daysUntil = daysUntil,
                isTodayTransition = (daysUntil == 0)
            )
        }

        // Tìm giờ giao tiết hiện tại (curIdx)
        var dCur = (curIdx * 15.0 - degNow) % 360.0
        if (dCur > 180.0) dCur -= 360.0
        if (dCur > 0.0) dCur -= 360.0
        val curMs = findExactSolarTermMillis(jNow + dCur / 0.985647, curIdx)
        val currentDetail = buildDetail(curIdx, curMs)

        // Tìm các tiết khí tiếp theo
        val upcoming = ArrayList<SolarTermDetail>(upcomingLimit)
        for (k in 1..upcomingLimit) {
            val idx = (curIdx + k) % 24
            var dNext = (idx * 15.0 - degNow) % 360.0
            if (dNext <= 0.0) dNext += 360.0
            val nextMs = findExactSolarTermMillis(jNow + dNext / 0.985647, idx)
            upcoming.add(buildDetail(idx, nextMs))
        }

        return SolarTermStatus(
            current = currentDetail,
            next = upcoming[0],
            upcoming = upcoming
        )
    }

    fun getWidgetSolarTermLine(nowCal: Calendar): Pair<String, Boolean> {
        val status = getSolarTermStatus(nowCal, upcomingLimit = 1)
        val cur = status.current
        val nxt = status.next
        return when {
            cur.isTodayTransition -> Pair(
                "${cur.icon} Giao Tiết ${cur.name} (${cur.startClockText} hôm nay) • Kế: ${nxt.name} (${nxt.startDateShort})",
                true
            )
            nxt.isTodayTransition -> Pair(
                "${nxt.icon} Hôm nay giao Tiết ${nxt.name} lúc ${nxt.startClockText} (hiện: ${cur.name})",
                true
            )
            else -> Pair(
                "${cur.icon} Tiết ${cur.name} (${cur.season}) • Kế: ${nxt.name} (${nxt.startDateShort} - ${nxt.daysUntil}ng)",
                false
            )
        }
    }
}
