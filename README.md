# Thú Cưng Nổi

Đàn thú cưng 3D sống trên màn hình điện thoại Android, chạy vòng quanh phía trên mọi ứng dụng. Có mèo, chó, capybara, lợn, cánh cụt, gấu mèo, cua, vịt, chim và gà, chọn hiển thị từ 1 đến 10 con cùng lúc trong Cài đặt.

- **Gọi mở ứng dụng:** bấm đúp vào con vật, đọc tên ứng dụng. Nghe ra tên là nó chạy tới bấm mở liền; bạn ngừng nói khoảng 2 giây thì nó cũng thôi nghe. Mở được cả trang cài đặt của máy: Wi-Fi, Bluetooth, âm thanh, màn hình, pin…
- **Gọi bằng từ khóa:** bật **Nghe từ khóa** rồi nói “Mướp ơi mở Zalo” hoặc “gà ơi, mấy giờ rồi”. Chỉ con đang hiển thị mới trả lời.
- **Trò chuyện:** thỉnh thoảng một con nói phần trăm pin, ngày giờ hoặc thời tiết.
- **Chuồng:** chuồng gỗ, nhà nấm hoặc lều tuyết. Chạm để gọi cả đàn về ngủ hay thả ra.
- **Đồ dụ:** để máy yên 5 giây thì cá, xương, cà rốt, dưa, bánh quy, sâu hoặc bướm hiện ra dụ cả đàn chạy tới. Chạm màn hình là biến mất.
- **Thời tiết:** cũng lúc máy yên, mỗi con có lá rơi, gió hoặc mưa riêng quanh mình; đổi được cho từng con.
- **Đồ chơi:** chấm laser, bóng và cuộn len.

### [⬇ Tải bản mới nhất (APK)](https://github.com/ngovanhai130187-stack/thu-cung-noi/releases/latest/download/ThuCungNoi.apk)

Cần Android 12 trở lên, chạy được trên Android 17. [Xem mọi phiên bản](https://github.com/ngovanhai130187-stack/thu-cung-noi/releases)

<img src="docs/man-hinh.png" width="720" alt="Màn cài đặt, và đàn thú cưng 3D trên màn hình chính">

## Cài đặt

1. Tải tệp APK ở trên, mở ra và cho phép cài từ nguồn này. Máy Samsung có thể phải tắt **Auto Blocker** trước.
2. Mở ứng dụng, bật **Cho ra màn hình** rồi cấp quyền hiển thị trên ứng dụng khác.
3. Công tắc quyền bị mờ thì vào **Thông tin ứng dụng → ⋮ → Cho phép cài đặt bị hạn chế**.

## Cập nhật

Từ bản 2.1.0, mỗi lần mở ứng dụng nó tự xem có bản mới không. Có thì bấm **Cập nhật ngay**, ứng dụng tải về rồi Android hỏi lại trước khi cài đè; mọi lựa chọn vẫn giữ nguyên.

Tính năng này chỉ chạy khi repo ở chế độ công khai, vì ứng dụng xem trang Releases mà không đăng nhập.

## Quyền riêng tư

- Ứng dụng dùng mạng để xem và tải bản mới từ trang GitHub này, và để hỏi thời tiết nếu bạn đã gõ tên nơi ở. Khi đó chỉ tên nơi ấy được gửi tới [Open-Meteo](https://open-meteo.com/) (dữ liệu CC BY 4.0). Nó không xin vị trí, không dùng Trợ năng và không đọc nội dung màn hình.
- Micro chỉ bật khi bạn gọi con vật, trừ khi bạn tự bật **Nghe từ khóa** (mặc định tắt). Khi đó micro nghe liên tục, tốn pin hơn, tạm dừng lúc gọi điện hay phát nhạc. Giọng nói do dịch vụ nhận giọng nói của điện thoại xử lý, có thể gửi qua mạng tùy máy. Không cho dùng micro thì có ô để gõ tên ứng dụng.
- Ứng dụng chỉ xem tên các ứng dụng đã cài để mở theo lời bạn.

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
| `World.kt`, `PetSim.kt` | Hành vi cả đàn, đồ chơi, chuồng, đồ dụ, sai việc; thuần Kotlin |
| `PetTouch.kt` | Phân biệt chạm, vuốt ve, nhấc và lắc |
| `Species.kt` | Các loài, bộ lông, tốc độ |
| `Rig.kt`, `Models.kt` | Dựng hình 3D từ các khối đơn giản |
| `Shaders.kt`, `Camera.kt`, `GlStage.kt` | Vẽ bằng OpenGL ES 2.0 |
| `Effects.kt`, `PetSounds.kt` | Tim, chữ z, thẻ tên, chấm laser; tiếng kêu tổng hợp |
| `AppMatcher.kt`, `Apps.kt`, `ListenActivity.kt` | Nghe tên, tìm ứng dụng hay trang cài đặt khớp nhất rồi mở |
| `WakeWord.kt`, `WakeEar.kt` | Nghe từ khóa gọi con vật |
| `Chatter.kt`, `Talker.kt`, `Sky.kt` | Lời con vật nói, giọng đọc, thời tiết |
| `Updater.kt` | Xem, tải và cài bản mới |
| `PetOverlay.kt`, `PetService.kt` | Cửa sổ nổi, dịch vụ nền và thông báo |
| `MainActivity.kt`, `StageView.kt` | Màn cài đặt và khung chơi thử |

## Giới hạn

- Màn Cài đặt của Android và một số ứng dụng cần bảo mật tự ẩn mọi cửa sổ nổi. Rời màn đó thì cả đàn hiện lại.
- Sau khi khởi động lại điện thoại, phải mở ứng dụng một lần thì mới nghe từ khóa tiếp, do Android quy định.
- Nghe tiếng Việt cần điện thoại có dịch vụ nhận giọng nói, ví dụ ứng dụng Google.
- Android không cho ứng dụng biết ngón tay chạm ở đâu trong ứng dụng khác, chỉ biết lúc nào có chạm. Vì vậy con vật không tự đuổi theo ngón tay; muốn dẫn nó đi thì kéo chấm laser hoặc ném đồ chơi.
- Chỗ con vật đang đứng nhận chạm thay cho ứng dụng bên dưới. Kéo nó sang chỗ khác khi cần bấm vào đó.
