# Thú Cưng Nổi

Con vật nhỏ sống trên màn hình điện thoại Android, đi lại phía trên mọi ứng dụng. Có mèo, chó, capybara, lợn, cánh cụt và gấu mèo.

### [⬇ Tải bản mới nhất (APK)](https://github.com/ngovanhai130187-stack/thu-cung-noi/releases/latest/download/ThuCungNoi.apk)

Cần Android 12 trở lên, chạy được trên Android 17. [Xem mọi phiên bản](https://github.com/ngovanhai130187-stack/thu-cung-noi/releases)

<img src="docs/man-hinh.png" width="560" alt="Màn cài đặt, và con chó đuổi theo chấm laser trên màn hình chính">

## Cài đặt

1. Tải tệp APK ở trên, mở ra và cho phép cài từ nguồn này. Máy Samsung có thể phải tắt **Auto Blocker** trước.
2. Mở ứng dụng, bật **Cho ra màn hình** rồi cấp quyền hiển thị trên ứng dụng khác.
3. Công tắc quyền bị mờ thì vào **Thông tin ứng dụng → ⋮ → Cho phép cài đặt bị hạn chế**.

## Cập nhật

Trong ứng dụng, kéo xuống mục **Cập nhật** rồi bấm **Xem bản mới nhất**. Tải APK mới về và cài đè lên bản cũ, không cần gỡ.

Ứng dụng không có quyền Internet nên không tự báo khi có bản mới.

## Phát hành bản mới

1. Tăng số `appVersion` trong `app/build.gradle.kts`, ví dụ từ `1.1.0` lên `1.1.1`.
2. Đẩy lên nhánh `main`. GitHub Actions tự kiểm thử, build, ký và đăng APK lên trang Releases.

Không tăng số thì chỉ kiểm thử và build, không đăng gì.

## Nguồn gốc

Ý tưởng "con vật trên màn hình" lấy cảm hứng từ phần giới thiệu công khai của [Pet Cursor](https://github.com/vinhhd227/pet-cursor-issues) (@vinhhd227), một ứng dụng máy tính mã nguồn đóng. Điều khoản của Pet Cursor cấm dịch ngược, làm bản phái sinh và lấy hình, chuyển động, âm thanh ra dùng, nên dự án này không chứa phần nào của ứng dụng đó: mã, hình vẽ và tiếng kêu đều viết mới. Hai ứng dụng không liên quan tới nhau.

## Build

```sh
export ANDROID_HOME=/đường/dẫn/tới/sdk   # cần platforms;android-37.2 và build-tools
./gradlew testDebugUnitTest assembleRelease
```

APK nằm ở `app/build/outputs/apk/release/app-release.apk`, ký bằng khóa cố định có sẵn trong repo (`app/signing.p12`).

## Mã nguồn

| Tệp | Việc |
|---|---|
| `PetSim.kt` | Hành vi con vật và đồ chơi, thuần Kotlin |
| `PetTouch.kt` | Phân biệt chạm, vuốt ve, nhấc và lắc |
| `Species.kt` | Các loài, bộ lông, tốc độ |
| `PetArt.kt` | Vẽ bằng nét vector |
| `PetSounds.kt` | Tổng hợp tiếng kêu |
| `PetOverlay.kt` | Hai cửa sổ nổi: con vật và đồ chơi |
| `PetService.kt` | Dịch vụ nền và thông báo |
| `MainActivity.kt` | Màn cài đặt và khung chơi thử |

## Giới hạn

- Android không cho ứng dụng biết ngón tay chạm ở đâu trong ứng dụng khác, chỉ biết lúc nào có chạm. Vì vậy con vật không tự đuổi theo ngón tay; muốn dẫn nó đi thì kéo chấm laser hoặc ném đồ chơi.
- Chỗ con vật đang đứng nhận chạm thay cho ứng dụng bên dưới. Kéo nó sang chỗ khác khi cần bấm vào đó.
- Vài ứng dụng ngân hàng và màn hình bảo mật của hệ thống tự ẩn mọi cửa sổ nổi.
