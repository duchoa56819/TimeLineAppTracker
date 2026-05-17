# TimeLine App Tracker ⏳

TimeLine là một ứng dụng quản lý thời gian mạnh mẽ trên hệ điều hành Android, được xây dựng hoàn toàn bằng **Kotlin** và giao diện hiện đại **Jetpack Compose**. Ứng dụng giúp bạn theo dõi chính xác thời gian sử dụng điện thoại và cung cấp bộ đếm giờ cho các hoạt động ngoại tuyến (như tập thể dục, đọc sách, làm việc).

## 🌟 Tính năng nổi bật

- **Theo dõi tự động:** Tự động lấy thống kê thời gian bạn sử dụng các ứng dụng khác trên điện thoại một cách chính xác.
- **Biểu đồ trực quan sinh động:**
  - **Biểu đồ Tròn (Animated Donut Chart):** Hiển thị phân bổ thời gian sử dụng tổng quát trong Ngày/Tuần/Tháng với hiệu ứng xoay mượt mà.
  - **Biểu đồ Cột (Trend Bar Chart):** Theo dõi xu hướng tăng giảm thời gian sử dụng của từng ứng dụng/nhãn cụ thể qua các ngày trong tuần và tháng.
- **Hệ thống Nhãn (Tag/Category):** Tự động nhận diện và phân loại ứng dụng (MXH, Chat, Nghe Nhìn, Game...). Người dùng hoàn toàn có thể tự đổi nhãn theo ý thích (lưu trữ cục bộ).
- **Phân tích theo Nhóm:** Cho phép chuyển đổi linh hoạt giữa việc xem biểu đồ theo "Từng ứng dụng" hoặc gộp chung theo "Nhóm thẻ".
- **Đồng hồ bấm giờ thủ công:** Công cụ theo dõi các tác vụ ngoài điện thoại với giao diện vòng tròn tinh tế.
- **Hiệu suất cao:** Hoạt động độc lập sau khi cài đặt, tự động trích xuất icon gốc của ứng dụng trên máy.

## 🚀 Công nghệ sử dụng

- **Ngôn ngữ:** Kotlin
- **UI Framework:** Jetpack Compose (chuẩn Material 3 Design)
- **Kiến trúc:** MVVM (Model-View-ViewModel)
- **Xử lý bất đồng bộ:** Kotlin Coroutines & StateFlow
- **Giao tiếp Hệ thống Android:** `UsageStatsManager` (đo thời gian), `PackageManager` (lấy Icon), `SharedPreferences` (lưu trữ Nhãn).

## 🛠 Hướng dẫn cài đặt

### Cách 1: Cài đặt trực tiếp (Dành cho người dùng)
Nếu bạn chỉ muốn cài đặt và dùng thử, hãy tải file APK đã được biên dịch sẵn tại thư mục sau trong mã nguồn:
👉 `app/build/outputs/apk/debug/app-debug.apk` 
*(Sao chép file này vào điện thoại và chọn Cài đặt. Không yêu cầu bật chế độ Nhà phát triển).*

### Cách 2: Chạy qua Android Studio (Dành cho Lập trình viên)
1. Clone dự án về máy:
   ```bash
   git clone https://github.com/duchoa56819/TimeLineAppTracker.git
   ```
2. Mở thư mục dự án bằng **Android Studio**.
3. Đợi Gradle đồng bộ (Sync) hoàn tất các thư viện.
4. Bật chế độ **Developer Mode** & **USB Debugging** trên điện thoại Android của bạn (Android 7.0+). Cắm cáp kết nối điện thoại với máy tính.
5. Nhấn nút **Run (Shift + F10)** để cài đặt ứng dụng.
6. **Lưu ý quan trọng:** Khi mở ứng dụng lần đầu, TimeLine sẽ yêu cầu quyền **Usage Access (Truy cập dữ liệu sử dụng)**. Bạn hãy bấm vào nút "Mở Cài đặt" và cấp quyền cho app để biểu đồ hoạt động.

## 📸 Hình ảnh giao diện (Screenshots)

*(Gợi ý: Cập nhật hình ảnh chụp màn hình ứng dụng tại đây để làm nổi bật README của bạn)*

## 📄 Giấy phép (License)
Dự án được phân phối tự do để học tập và phát triển.

---
*Phát triển bởi [duchoa56819](https://github.com/duchoa56819)*
