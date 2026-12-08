package co.dulpansr.minicloud

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

internal enum class AppLanguage(
    val code: String,
    val flag: String,
    val label: String,
) {
    INDONESIAN("id", "🇮🇩", "Bahasa Indonesia"),
    ENGLISH("en", "🇺🇸", "English"),
    CHINESE("zh", "🇨🇳", "中文"),
    JAPANESE("ja", "🇯🇵", "日本語"),
    KOREAN("ko", "🇰🇷", "한국어");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: INDONESIAN
    }
}

internal val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.INDONESIAN }

private val translations = """
Dulpansr Drive|Dulpansr Drive|Dulpansr Drive|Dulpansr Drive|Dulpansr Drive
Beranda|Home|首页|ホーム|홈
Apps|Apps|应用|アプリ|앱
Pengaturan|Settings|设置|設定|설정
Pilih tema|Choose theme|选择主题|テーマを選択|테마 선택
Pilih bahasa|Choose language|选择语言|言語を選択|언어 선택
Bahasa aplikasi|App language|应用语言|アプリの言語|앱 언어
Bahasa|Language|语言|言語|언어
Selesai|Done|完成|完了|완료
Tampilan|Appearance|外观|表示|화면
Sistem|System|跟随系统|システム|시스템
Terang|Light|浅色|ライト|라이트
Gelap|Dark|深色|ダーク|다크
Pilih tema yang nyaman untuk Dulpansr Drive.|Choose a theme for Dulpansr Drive.|选择适合 Dulpansr Drive 的主题。|Dulpansr Drive のテーマを選択してください。|Dulpansr Drive 테마를 선택하세요.
Keluar dari aplikasi?|Exit the app?|退出应用？|アプリを終了しますか？|앱을 종료할까요?
Hentikan server & keluar|Stop server & exit|停止服务器并退出|サーバーを停止して終了|서버 중지 후 종료
Tetap di aplikasi|Stay in app|留在应用中|アプリに戻る|앱에 머무르기
Keluar|Exit|退出|終了|종료
Status koneksi|Connection status|连接状态|接続状態|연결 상태
Server lokal|Local server|本地服务器|ローカルサーバー|로컬 서버
Cloudflare Tunnel|Cloudflare Tunnel|Cloudflare Tunnel|Cloudflare Tunnel|Cloudflare Tunnel
FTP lokal|Local FTP|本地 FTP|ローカル FTP|로컬 FTP
FTP lokal aktif|Local FTP is active|本地 FTP 已启动|ローカル FTP は稼働中|로컬 FTP 실행 중
FTP belum dijalankan|FTP is not running|FTP 尚未启动|FTP は起動していません|FTP가 실행되고 있지 않습니다
Sembunyikan detail|Hide details|隐藏详情|詳細を隠す|세부정보 숨기기
Lihat detail koneksi & log|Connection details & logs|连接详情和日志|接続の詳細とログ|연결 세부정보 및 로그
Salin Log|Copy logs|复制日志|ログをコピー|로그 복사
Bersihkan|Clear|清除|クリア|지우기
Belum ada aktivitas atau keluaran dari server.|No server activity or output yet.|暂无服务器活动或输出。|サーバーのアクティビティや出力はありません。|서버 활동이나 출력이 없습니다.
Apa itu Dulpansr Drive?|What is Dulpansr Drive?|什么是 Dulpansr Drive？|Dulpansr Drive とは？|Dulpansr Drive란?
Baca selengkapnya|Read more|阅读更多|続きを読む|더 보기
Tutup|Close|关闭|閉じる|닫기
Penyimpanan|Storage|存储|ストレージ|저장공간
Pilih memori penyimpanan|Choose storage|选择存储设备|ストレージを選択|저장공간 선택
Atur|Manage|管理|設定|관리
Port Akses|Access ports|访问端口|アクセスポート|접속 포트
Akses lokal, publik, dan FTP|Local, public, and FTP access|本地、公开和 FTP 访问|ローカル・公開・FTP 接続|로컬·공개·FTP 접속
LOKAL|LOCAL|本地|ローカル|로컬
Perangkat ini|This device|此设备|このデバイス|이 기기
PUBLIK|PUBLIC|公开|公開|공개
Melalui Tunnel|Through Tunnel|通过 Tunnel|Tunnel 経由|Tunnel 경유
FTP LOKAL|LOCAL FTP|本地 FTP|ローカル FTP|로컬 FTP
Website|Website|网站|ウェブサイト|웹사이트
WebDAV|WebDAV|WebDAV|WebDAV|WebDAV
Alamat FTP|FTP address|FTP 地址|FTP アドレス|FTP 주소
Jalankan server dahulu|Start the server first|请先启动服务器|先にサーバーを起動してください|먼저 서버를 시작하세요
Salin|Copy|复制|コピー|복사
Buka Website di browser aplikasi|Open website in app browser|在应用浏览器中打开网站|アプリ内ブラウザーで開く|앱 브라우저에서 열기
Google Drive|Google Drive|Google 云端硬盘|Google ドライブ|Google 드라이브
Kirim File via QR|Send files via QR|通过二维码发送文件|QR でファイルを送信|QR로 파일 보내기
Kirim atau terima file melalui Wi-Fi lokal.|Send or receive files over local Wi-Fi.|通过本地 Wi-Fi 发送或接收文件。|ローカル Wi-Fi でファイルを送受信します。|로컬 Wi-Fi로 파일을 보내거나 받습니다.
SEGERA|COMING SOON|即将推出|近日公開|출시 예정
Akses file di Google Drive.|Access files in Google Drive.|访问 Google 云端硬盘中的文件。|Google ドライブのファイルにアクセスします。|Google 드라이브 파일에 액세스합니다.
APK Extractor|APK Extractor|APK 提取器|APK 抽出|APK 추출기
Ekstrak APK dan simpan ikon aplikasi.|Extract APKs and save app icons.|提取 APK 并保存应用图标。|APK を抽出してアプリアイコンを保存します。|APK를 추출하고 앱 아이콘을 저장합니다.
Penggunaan|Usage|使用情况|利用状況|사용량
Penggunaan Data|Data usage|流量使用情况|データ使用量|데이터 사용량
Wi-Fi dan jaringan seluler.|Wi-Fi and mobile networks.|Wi-Fi 和移动网络。|Wi-Fi とモバイルネットワーク。|Wi-Fi 및 모바일 네트워크.
Panduan|Guide|指南|ガイド|가이드
Cara konfigurasi dan penggunaan.|Setup and usage guide.|设置和使用指南。|設定と使い方。|설정 및 사용 안내.
Changelog|Changelog|更新日志|変更履歴|변경 기록
Riwayat rilis dan pembaruan.|Release and update history.|版本和更新记录。|リリースと更新履歴。|릴리스 및 업데이트 내역.
Link rilis|Release link|发行版链接|リリースリンク|릴리스 링크
File APK|APK file|APK 文件|APK ファイル|APK 파일
Cari aplikasi|Search apps|搜索应用|アプリを検索|앱 검색
Aplikasi tidak ditemukan|App not found|未找到应用|アプリが見つかりません|앱을 찾을 수 없음
Coba nama aplikasi atau nama paket yang berbeda.|Try another app name or package name.|请尝试其他应用名称或软件包名。|別のアプリ名またはパッケージ名をお試しください。|다른 앱 이름 또는 패키지 이름을 입력하세요.
Sedang memuat aplikasi|Loading apps|正在加载应用|アプリを読み込み中|앱을 불러오는 중
Tidak ada aplikasi pengguna yang ditemukan.|No user apps found.|未找到用户应用。|ユーザーアプリが見つかりません。|사용자 앱이 없습니다.
Temukan aplikasi terpasang, lalu ekspor APK utama, simpan ikon, atau bagikan.|Find installed apps, export the base APK, save icons, or share.|查找已安装的应用，导出基础 APK、保存图标或分享。|インストール済みアプリを探して、APK の抽出、アイコン保存、共有ができます。|설치된 앱을 찾아 기본 APK 추출, 아이콘 저장 또는 공유를 할 수 있습니다.
Extract APK|Extract APK|提取 APK|APK を抽出|APK 추출
App info|App info|应用信息|アプリ情報|앱 정보
Save icon|Save icon|保存图标|アイコンを保存|아이콘 저장
Share|Share|分享|共有|공유
Ringkasan pemakaian jaringan aplikasi.|App network usage summary.|应用网络使用情况摘要。|アプリのネットワーク使用量の概要。|앱 네트워크 사용량 요약.
Perbarui|Refresh|刷新|更新|새로고침
Hari ini|Today|今天|今日|오늘
7 hari|7 days|7 天|7 日間|7일
Bulan ini|This month|本月|今月|이번 달
Diterima / unduh|Received / downloaded|接收 / 下载|受信 / ダウンロード|수신 / 다운로드
Dikirim / unggah|Sent / uploaded|发送 / 上传|送信 / 업ロード|전송 / 업로드
Diterima|Received|接收|受信|수신
Dikirim|Sent|发送|送信|전송
Jaringan seluler|Mobile network|移动网络|モバイルネットワーク|모바일 네트워크
Buka Usage Access|Open Usage Access|打开使用情况访问权限|Usage Access を開く|Usage Access 열기
Statistik untuk UID aplikasi biasanya tersedia tanpa akses tambahan.|App UID statistics are usually available without extra access.|应用 UID 统计通常无需额外权限。|アプリ UID の統計には通常、追加のアクセス権は不要です。|앱 UID 통계는 일반적으로 추가 권한 없이 사용할 수 있습니다.
Termasuk aktivitas aplikasi di latar depan dan latar belakang.|Includes foreground and background app activity.|包含应用前台和后台活动。|アプリのフォアグラウンドとバックグラウンドの動作を含みます。|앱의 포그라운드 및 백그라운드 활동을 포함합니다.
Total hari ini|Total today|今日总计|今日の合計|오늘 합계
Total 7 hari|Total 7 days|近 7 天总计|過去 7 日間の合計|최근 7일 합계
Total bulan ini|Total this month|本月总计|今月の合計|이번 달 합계
Data mengikuti statistik jaringan Android per UID aplikasi, termasuk WebView, transfer file, server, Tunnel, dan proses latar belakang. Pembaruan dapat tertunda dan nilainya tidak selalu sama persis dengan hitungan kuota operator.|Data is based on Android network statistics for this app UID, including WebView, file transfers, server, Tunnel, and background activity. Updates may be delayed and may differ from carrier usage.|数据依据 Android 按应用 UID 统计的网络流量，包括 WebView、文件传输、服务器、Tunnel 和后台活动。统计可能延迟，且与运营商流量不完全一致。|データは Android のアプリ UID 別ネットワーク統計に基づきます。WebView、ファイル転送、サーバー、Tunnel、バックグラウンド動作を含みます。更新に時間がかかる場合があり、通信事業者の使用量と異なることがあります。|데이터는 WebView, 파일 전송, 서버, Tunnel 및 백그라운드 활동을 포함한 Android 앱 UID별 네트워크 통계를 기반으로 합니다. 업데이트가 지연되거나 통신사 사용량과 다를 수 있습니다.
Terakhir diperbarui|Last updated|最后更新|最終更新|마지막 업데이트
DALAM PENGEMBANGAN|IN DEVELOPMENT|开发中|開発中|개발 중
Penyempurnaan aplikasi|App improvements|应用改进|アプリの改善|앱 개선
Kirim dan terima file melalui QR di jaringan Wi-Fi lokal.|Send and receive files using QR on the local Wi-Fi network.|通过本地 Wi-Fi 网络上的二维码发送和接收文件。|ローカル Wi-Fi ネットワークで QR を使ってファイルを送受信します。|로컬 Wi-Fi 네트워크에서 QR을 사용해 파일을 보내고 받습니다.
Menambahkan ikon Web UI dan dukungan instalasi PWA.|Added a Web UI icon and PWA installation support.|添加 Web UI 图标和 PWA 安装支持。|Web UI アイコンと PWA インストールに対応しました。|Web UI 아이콘과 PWA 설치 지원을 추가했습니다.
Mempercepat pemuatan ulang daftar WebDAV dengan cache singkat.|Accelerated WebDAV listing refreshes with a short-lived cache.|通过短时缓存加快 WebDAV 列表刷新。|短時間キャッシュで WebDAV の一覧更新を高速化しました。|짧은 캐시로 WebDAV 목록 새로고침을 빠르게 했습니다.
Port Akses dan browser internal dibuat lebih ringkas.|Access ports and the in-app browser are more compact.|精简访问端口和应用内浏览器。|アクセスポートとアプリ内ブラウザーをよりコンパクトにしました。|접속 포트와 앱 내 브라우저를 간결하게 개선했습니다.
Menambahkan ringkasan penggunaan data Wi-Fi dan seluler.|Added Wi-Fi and mobile data usage summaries.|新增 Wi-Fi 和移动数据用量摘要。|Wi-Fi とモバイルデータの使用量表示を追加しました。|Wi-Fi 및 모바일 데이터 사용량 요약을 추가했습니다.
Merapikan pencarian APK dan status pemuatan aplikasi.|Improved APK search and app loading status.|优化 APK 搜索和应用加载状态。|APK 検索とアプリ読み込み状態を改善しました。|APK 검색 및 앱 로딩 상태를 개선했습니다.
Menyederhanakan Changelog dan nama file APK.|Simplified the changelog and APK filename.|简化更新日志和 APK 文件名。|変更履歴と APK ファイル名を簡素化しました。|변경 기록과 APK 파일명을 간결하게 했습니다.
Panduan penggunaan web|Web usage guide|网页使用指南|Web 利用ガイド|웹 사용 안내
Menambahkan halaman /docs dan tautan dokumentasi pada Web UI.|Added the /docs page and a documentation link to the Web UI.|在 Web UI 中添加 /docs 页面和文档链接。|Web UI に /docs ページとドキュメントリンクを追加しました。|Web UI에 /docs 페이지와 문서 링크를 추가했습니다.
Menambahkan tombol Explorer Docs dan panduan penggunaan publik.|Added the Explorer Docs button and a public usage guide.|添加 Explorer Docs 按钮和公开使用指南。|Explorer Docs ボタンと公開利用ガイドを追加しました。|Explorer Docs 버튼과 공개 사용 안내를 추가했습니다.
Rilis APK Android pertama|First Android APK release|首个 Android APK 发行版|最初の Android APK リリース|첫 Android APK 릴리스
Menerbitkan APK debug untuk pengujian awal Dulpansr Drive.|Published a debug APK for early Dulpansr Drive testing.|发布用于早期测试 Dulpansr Drive 的调试 APK。|Dulpansr Drive の初期テスト用デバッグ APK を公開しました。|Dulpansr Drive 초기 테스트용 디버그 APK를 공개했습니다.
Rilis ini merupakan build uji coba, bukan rilis Google Play Store.|This is a test build, not a Google Play Store release.|这是测试版本，并非 Google Play 商店正式版。|これはテストビルドであり、Google Play ストア版ではありません。|이 빌드는 테스트용이며 Google Play 스토어 정식 버전이 아닙니다.
Port Akses lebih ringkas: alamat lokal, publik, FTP.|More compact access ports for local, public, and FTP addresses.|精简本地、公开和 FTP 地址入口。|ローカル・公開・FTP アドレスをよりコンパクトにしました。|로컬·공개·FTP 주소 화면을 간결하게 개선했습니다.
Website dan WebDAV dibuka di browser dalam aplikasi, termasuk alur unggah dan unduhan.|Open Website and WebDAV in the in-app browser, including uploads and downloads.|网站和 WebDAV 在应用内浏览器中打开，支持上传和下载。|Web サイトと WebDAV をアプリ内ブラウザーで開き、アップロードとダウンロードに対応しました。|웹사이트와 WebDAV를 앱 내 브라우저에서 열고 업로드와 다운로드를 지원합니다.
Hubungkan akun Google setelah konfigurasi OAuth tersedia.|Connect a Google account when OAuth is configured.|配置 OAuth 后连接 Google 账号。|OAuth 設定後に Google アカウントを接続します。|OAuth 설정 후 Google 계정을 연결하세요.
Panduan Dulpansr Drive|Dulpansr Drive guide|Dulpansr Drive 指南|Dulpansr Drive ガイド|Dulpansr Drive 안내
Ikuti urutan langkah berikut agar server lokal, Tunnel, WebDAV, dan FTP berjalan lancar.|Follow these steps to set up the local server, Tunnel, WebDAV, and FTP.|按步骤配置本地服务器、Tunnel、WebDAV 和 FTP。|ローカルサーバー、Tunnel、WebDAV、FTP を順に設定してください。|로컬 서버, Tunnel, WebDAV 및 FTP를 순서대로 설정하세요.
Pastikan izin dan lokasi file siap sebelum menjalankan server.|Make sure permissions and file location are ready before starting the server.|启动服务器前，请确认权限和文件位置已准备就绪。|サーバーを起動する前に、権限と保存場所を確認してください。|서버를 시작하기 전에 권한과 파일 위치를 확인하세요.
Alamat situs|Website address|网站地址|ウェブサイトのアドレス|웹사이트 주소
Halaman tidak tersedia|Page unavailable|页面不可用|ページを表示できません|페이지를 사용할 수 없음
Coba lagi|Try again|重试|再試行|다시 시도
Login WebDAV|WebDAV login|WebDAV 登录|WebDAV ログイン|WebDAV 로그인
Username|Username|用户名|ユーザー名|사용자 이름
Password WebDAV|WebDAV password|WebDAV 密码|WebDAV パスワード|WebDAV 비밀번호
Gunakan format PASSWORD#PIN. Username boleh diisi nama apa pun.|Use PASSWORD#PIN format. The username can be any name.|请使用 PASSWORD#PIN 格式。用户名可以任意填写。|PASSWORD#PIN 形式を使用してください。ユーザー名は任意です。|PASSWORD#PIN 형식을 사용하세요. 사용자 이름은 아무 이름이나 입력할 수 있습니다.
Masuk|Sign in|登录|ログイン|로그인
Batal|Cancel|取消|キャンセル|취소
Pilih bahasa untuk seluruh aplikasi.|Choose a language for the entire app.|选择整个应用的语言。|アプリ全体の言語を選択してください。|앱 전체에서 사용할 언어를 선택하세요.
Admin Vault|Vault admin|Vault 管理|Vault 管理者|Vault 관리자
Atur URL consumer dan key untuk sinkronisasi.|Set the consumer URL and key for synchronization.|设置用于同步的 consumer URL 和 key。|同期用の consumer URL と key を設定します。|동기화를 위한 consumer URL과 key를 설정합니다.
Atur lokasi penyimpanan dari Pengaturan.|Set the storage location in Settings.|请在“设置”中选择存储位置。|設定から保存先を設定してください。|설정에서 저장 위치를 지정하세요.
Buka Cloudflare Zero Trust|Open Cloudflare Zero Trust|打开 Cloudflare Zero Trust|Cloudflare Zero Trust を開く|Cloudflare Zero Trust 열기
Cache upload sementara berada di folder privat aplikasi dan akan terhapus saat aplikasi di-uninstall. Simpan file cadangan di SD card atau lokasi lain yang tidak ikut dihapus.|Temporary upload cache is stored in the app's private folder and removed when the app is uninstalled. Keep backups on an SD card or another location that is not removed.|临时上传缓存保存在应用私有目录中，卸载应用时会删除。请将备份保存在 SD 卡或其他不会被删除的位置。|一時アップロードキャッシュはアプリのプライベートフォルダーに保存され、アンインストール時に削除されます。バックアップは SD カードなど別の場所に保存してください。|임시 업로드 캐시는 앱 전용 폴더에 저장되며 앱을 삭제하면 함께 삭제됩니다. 백업은 SD 카드 등 별도 위치에 저장하세요.
Cadangan & Pemulihan|Backup & restore|备份与恢复|バックアップと復元|백업 및 복원
Ekspor pengaturan ke file agar bisa dipulihkan setelah instal ulang. ENV_VAULT_KEY dan data file tidak disertakan.|Export settings to restore them after reinstalling. ENV_VAULT_KEY and file data are excluded.|导出设置以便重新安装后恢复。不包含 ENV_VAULT_KEY 和文件数据。|再インストール後に復元できるよう設定をエクスポートします。ENV_VAULT_KEY とファイルデータは含まれません。|재설치 후 복원할 수 있도록 설정을 내보냅니다. ENV_VAULT_KEY와 파일 데이터는 포함되지 않습니다.
Ekspor|Export|导出|エクスポート|내보내기
Pulihkan|Restore|恢复|復元|복원
Environment Vault|Environment Vault|Environment Vault|Environment Vault|Environment Vault
Hentikan Server|Stop server|停止服务器|サーバーを停止|서버 중지
Hentikan server terlebih dahulu sebelum mengubah lokasi memori penyimpanan agar akses file tidak terputus.|Stop the server before changing storage to avoid interrupting file access.|更改存储位置前请先停止服务器，以免中断文件访问。|ファイルアクセスを中断しないよう、保存先を変更する前にサーバーを停止してください。|파일 접근이 끊기지 않도록 저장 위치를 바꾸기 전에 서버를 중지하세요.
Izin & Notif.|Permissions & notifications|权限与通知|権限と通知|권한 및 알림
Izin & Notifikasi|Permissions & notifications|权限与通知|権限と通知|권한 및 알림
Memori Penyimpanan|Storage|存储设备|ストレージ|저장공간
Pilih folder lain (SAF)|Choose another folder (SAF)|选择其他文件夹 (SAF)|別のフォルダーを選択 (SAF)|다른 폴더 선택 (SAF)
Pilih lokasi penyimpanan yang akan dibagikan oleh server:|Choose the storage location to share through the server:|选择要通过服务器共享的存储位置：|サーバーで共有する保存先を選択してください:|서버에서 공유할 저장 위치를 선택하세요:
SELAMAT DATANG|WELCOME|欢迎|ようこそ|환영합니다
Server Masih Berjalan|Server is still running|服务器仍在运行|サーバーはまだ実行中です|서버가 아직 실행 중입니다
Server sedang berjalan — hentikan server terlebih dahulu untuk mengganti memori.|The server is running — stop it before changing storage.|服务器正在运行——更改存储设备前请先停止服务器。|サーバーが実行中です。保存先を変更する前に停止してください。|서버가 실행 중입니다. 저장 위치를 바꾸기 전에 서버를 중지하세요.
Status JSON|JSON status|JSON 状态|JSON ステータス|JSON 상태
Belum dirilis di Play Store. Website dan koneksi perangkat tersedia saat server aktif; akses publik memerlukan Tunnel aktif.|Not released on the Play Store. The website and device connections are available while the server is running; public access requires an active Tunnel.|尚未在 Play 商店发布。服务器运行时可访问网站和设备连接；公开访问需要启用 Tunnel。|Play ストアでは未公開です。サーバー実行中は Web サイトとデバイス接続を利用できます。公開アクセスには Tunnel が必要です。|Play 스토어에 출시되지 않았습니다. 서버가 실행 중이면 웹사이트와 기기 연결을 사용할 수 있으며, 공개 접속에는 Tunnel이 필요합니다.
Developer — Dulpan Adi Saragih|Developer — Dulpan Adi Saragih|开发者 — Dulpan Adi Saragih|開発者 — Dulpan Adi Saragih|개발자 — Dulpan Adi Saragih
Dulpansr Drive membagikan penyimpanan internal atau kartu SD perangkat ini melalui Website, Windows Explorer, Android, dan iPhone.|Dulpansr Drive shares this device's internal or SD card storage through a website, Windows Explorer, Android, and iPhone.|Dulpansr Drive 可通过网站、Windows Explorer、Android 和 iPhone 共享此设备的内部存储或 SD 卡。|Dulpansr Drive は、この端末の内部ストレージまたは SD カードを Web サイト、Windows Explorer、Android、iPhone から共有します。|Dulpansr Drive는 이 기기의 내부 저장소 또는 SD 카드를 웹사이트, Windows Explorer, Android 및 iPhone과 공유합니다.
Privasi: File tetap tersimpan di perangkat. Akses jarak jauh memerlukan server dan Tunnel aktif. Lihat Panduan untuk konfigurasi Vault.|Privacy: Files stay on the device. Remote access requires an active server and Tunnel. See the Guide for Vault setup.|隐私：文件保存在设备上。远程访问需要启用服务器和 Tunnel。请参阅指南配置 Vault。|プライバシー：ファイルは端末に保存されます。リモートアクセスにはサーバーと Tunnel が必要です。Vault の設定はガイドをご覧ください。|개인정보: 파일은 기기에 저장됩니다. 원격 접속에는 서버와 Tunnel이 필요합니다. Vault 설정은 안내를 확인하세요.
Bagikan Aplikasi|Share app|分享应用|アプリを共有|앱 공유
Pilih cara membagikan Dulpansr Drive.|Choose how to share Dulpansr Drive.|选择分享 Dulpansr Drive 的方式。|Dulpansr Drive の共有方法を選択してください。|Dulpansr Drive 공유 방법을 선택하세요.
Memori terpilih tidak terhubung|Selected storage is not connected|所选存储设备未连接|選択したストレージに接続されていません|선택한 저장소가 연결되어 있지 않습니다
Hapus pencarian|Clear search|清除搜索|検索をクリア|검색 지우기
Notifikasi|Notifications|通知|通知|알림
Izinkan akses|Allow access|允许访问|アクセスを許可|접근 허용
Aktif — indikator server dapat ditampilkan.|Enabled — the server indicator can be shown.|已启用——可显示服务器指示器。|有効 — サーバーインジケーターを表示できます。|사용 — 서버 표시기를 표시할 수 있습니다.
Belum aktif — diperlukan untuk menjalankan server di latar belakang.|Disabled — required to run the server in the background.|未启用——后台运行服务器需要此权限。|無効 — サーバーをバックグラウンドで実行するには必要です。|사용 안 함 — 서버를 백그라운드에서 실행하려면 필요합니다.
Akses penyimpanan penuh sudah diizinkan.|Full storage access is allowed.|已允许完整存储访问权限。|すべてのストレージへのアクセスが許可されています。|전체 저장소 접근이 허용되었습니다.
Izinkan Dulpansr Drive membaca memori perangkat.|Allow Dulpansr Drive to read device storage.|允许 Dulpansr Drive 读取设备存储。|Dulpansr Drive に端末ストレージの読み取りを許可してください。|Dulpansr Drive가 기기 저장소를 읽도록 허용하세요.
Semua memori terpasang|All connected storage|所有已连接存储|接続中のすべてのストレージ|연결된 모든 저장소
Semua memori|All storage|所有存储|すべてのストレージ|모든 저장소
Folder penyimpanan belum dipilih|No storage folder selected|尚未选择存储文件夹|保存先フォルダーが選択されていません|저장 폴더가 선택되지 않았습니다
Kapasitas tidak tersedia.|Capacity unavailable.|容量不可用。|容量を取得できません。|용량을 확인할 수 없습니다.
Izin folder tidak aktif:|Folder permission inactive:|文件夹权限未启用：|フォルダーの権限が無効です:|폴더 권한이 비활성화됨:
Kapasitas tidak dapat dibaca:|Could not read capacity:|无法读取容量：|容量を読み取れません:|용량을 읽을 수 없음:
Lokasi penyimpanan tidak valid:|Invalid storage location:|存储位置无效：|保存先が無効です:|저장 위치가 올바르지 않음:
Kapasitas belum tersedia.|Capacity is not available yet.|容量暂不可用。|容量はまだ利用できません。|용량을 아직 확인할 수 없습니다.
Memori tidak tersedia|Storage unavailable|存储不可用|ストレージを利用できません|저장소를 사용할 수 없음
Memori Perangkat (tidak tersedia)|Device storage (unavailable)|设备存储（不可用）|端末ストレージ（利用不可）|기기 저장소(사용 불가)
SD/USB belum terpasang|SD/USB not connected|未连接 SD/USB|SD/USB が接続されていません|SD/USB가 연결되지 않음
Pilih memori|Choose storage|选择存储设备|ストレージを選択|저장공간 선택
Buat consumer di Admin Vault|Create a consumer in Admin Vault|在 Admin Vault 中创建 consumer|Admin Vault で consumer を作成|Admin Vault에서 consumer 만들기
Masuk ke dulpansr.co → Admin → Admin Vault, buka project personal-clouds-sdcard-mini, lalu salin ENV_VAULT_URL dan ENV_VAULT_KEY.|Go to dulpansr.co → Admin → Admin Vault, open the personal-clouds-sdcard-mini project, then copy ENV_VAULT_URL and ENV_VAULT_KEY.|前往 dulpansr.co → Admin → Admin Vault，打开 personal-clouds-sdcard-mini 项目，然后复制 ENV_VAULT_URL 和 ENV_VAULT_KEY。|dulpansr.co → Admin → Admin Vault に移動し、personal-clouds-sdcard-mini プロジェクトを開いて ENV_VAULT_URL と ENV_VAULT_KEY をコピーします。|dulpansr.co → Admin → Admin Vault로 이동해 personal-clouds-sdcard-mini 프로젝트를 열고 ENV_VAULT_URL과 ENV_VAULT_KEY를 복사하세요.
Simpan & sinkronkan Vault|Save & sync Vault|保存并同步 Vault|Vault を保存して同期|Vault 저장 및 동기화
Buka Pengaturan, isi ENV_VAULT_URL dan ENV_VAULT_KEY, lalu tekan Simpan & Sync Env. Pastikan Status JSON bernilai active dan confirmed.|Open Settings, enter ENV_VAULT_URL and ENV_VAULT_KEY, then tap Save & Sync Env. Make sure the JSON status is active and confirmed.|打开“设置”，填写 ENV_VAULT_URL 和 ENV_VAULT_KEY，然后点击“保存并同步环境变量”。确认 JSON 状态为 active 和 confirmed。|設定を開き、ENV_VAULT_URL と ENV_VAULT_KEY を入力して「環境を保存して同期」をタップします。JSON ステータスが active と confirmed であることを確認してください。|설정을 열고 ENV_VAULT_URL과 ENV_VAULT_KEY를 입력한 다음 저장 및 환경 동기화를 누르세요. JSON 상태가 active 및 confirmed인지 확인하세요.
Pasang token & rute Cloudflare Tunnel|Set up the Cloudflare Tunnel token and route|设置 Cloudflare Tunnel 令牌和路由|Cloudflare Tunnel のトークンとルートを設定|Cloudflare Tunnel 토큰 및 경로 설정
Simpan token tunnel dengan nama CLOUDFLARE_TUNNEL_TOKEN di Vault, lalu arahkan Public Hostname drive.dulpansr.co ke http://127.0.0.1:8080.|Save the tunnel token in Vault as CLOUDFLARE_TUNNEL_TOKEN, then point the drive.dulpansr.co Public Hostname to http://127.0.0.1:8080.|在 Vault 中将隧道令牌保存为 CLOUDFLARE_TUNNEL_TOKEN，然后将 drive.dulpansr.co 公共主机名指向 http://127.0.0.1:8080。|Vault に CLOUDFLARE_TUNNEL_TOKEN という名前でトンネルトークンを保存し、drive.dulpansr.co の Public Hostname を http://127.0.0.1:8080 に向けます。|Vault에 터널 토큰을 CLOUDFLARE_TUNNEL_TOKEN으로 저장하고 drive.dulpansr.co Public Hostname을 http://127.0.0.1:8080로 지정하세요.
Atur izin & jalankan server|Set permissions and start the server|设置权限并启动服务器|権限を設定してサーバーを起動|권한 설정 및 서버 시작
Buka Pengaturan → Izin & Notif. Aktifkan Notifikasi, beri akses penyimpanan, lalu pilih memori internal, SD/USB yang terpasang (Android 11+), semua memori, atau folder SAF sebelum menekan Jalankan.|Open Settings → Permissions & notifications. Enable notifications, grant storage access, then choose internal storage, connected SD/USB (Android 11+), all storage, or a SAF folder before tapping Start.|打开“设置”→“权限与通知”。启用通知、授予存储访问权限，然后选择内部存储、已连接的 SD/USB（Android 11+）、所有存储或 SAF 文件夹，再点击启动。|設定 → 権限と通知を開きます。通知を有効にしてストレージアクセスを許可し、内部ストレージ、接続中の SD/USB（Android 11+）、すべてのストレージ、または SAF フォルダーを選択してから開始をタップします。|설정 → 권한 및 알림을 여세요. 알림을 켜고 저장소 접근을 허용한 다음 내부 저장소, 연결된 SD/USB(Android 11+), 전체 저장소 또는 SAF 폴더를 선택하고 시작을 누르세요.
Hubungkan dari perangkat lain|Connect from another device|从其他设备连接|別のデバイスから接続|다른 기기에서 연결
• Browser: https://drive.dulpansr.co/|• Browser: https://drive.dulpansr.co/|• 浏览器：https://drive.dulpansr.co/|• ブラウザー: https://drive.dulpansr.co/|• 브라우저: https://drive.dulpansr.co/
• Windows / Owlfiles (WebDAV): https://drive.dulpansr.co/dav/|• Windows / Owlfiles (WebDAV): https://drive.dulpansr.co/dav/|• Windows / Owlfiles (WebDAV)：https://drive.dulpansr.co/dav/|• Windows / Owlfiles (WebDAV): https://drive.dulpansr.co/dav/|• Windows / Owlfiles (WebDAV): https://drive.dulpansr.co/dav/
• Samsung My Files (LAN): FTP ke IP HP port 2121 (Keamanan: Tidak ada, Sandi: PASSWORD#PIN).|• Samsung My Files (LAN): Connect by FTP to the phone's IP on port 2121 (Security: None, Password: PASSWORD#PIN).|• Samsung My Files（局域网）：通过 FTP 连接手机 IP 的 2121 端口（安全性：无，密码：PASSWORD#PIN）。|• Samsung My Files（LAN）：スマートフォンの IP アドレスの 2121 ポートへ FTP 接続（セキュリティ：なし、パスワード：PASSWORD#PIN）。|• Samsung My Files(LAN): 휴대폰 IP의 2121 포트에 FTP로 연결(보안: 없음, 비밀번호: PASSWORD#PIN).
Jika koneksi bermasalah|Troubleshooting connection issues|连接问题排查|接続のトラブルシューティング|연결 문제 해결
Error 1033 berarti konektor Tunnel belum terhubung. Cek Beranda → Lihat detail koneksi untuk melihat log terakhir.|Error 1033 means the Tunnel connector is not connected. Check Home → Connection details to see the latest logs.|错误 1033 表示 Tunnel 连接器尚未连接。请前往“主页”→“连接详情”查看最新日志。|エラー 1033 は Tunnel コネクターが接続されていないことを示します。ホーム → 接続の詳細で最新ログを確認してください。|오류 1033은 Tunnel 커넥터가 연결되지 않았다는 뜻입니다. 홈 → 연결 세부정보에서 최근 로그를 확인하세요.
Kembali|Back|返回|戻る|뒤로
Buka alamat|Open address|打开地址|アドレスを開く|주소 열기
Muat ulang|Reload|重新加载|再読み込み|새로고침
Tautan jenis ini tidak didukung di browser aplikasi.|This link type is not supported in the in-app browser.|应用内浏览器不支持此类链接。|この種類のリンクはアプリ内ブラウザーでサポートされていません。|앱 내 브라우저에서 지원하지 않는 링크 형식입니다.
Halaman tidak dapat dimuat.|Page could not be loaded.|无法加载页面。|ページを読み込めませんでした。|페이지를 불러올 수 없습니다.
Sertifikat HTTPS tidak valid. Koneksi dibatalkan.|Invalid HTTPS certificate. Connection cancelled.|HTTPS 证书无效。连接已取消。|HTTPS 証明書が無効です。接続をキャンセルしました。|HTTPS 인증서가 유효하지 않습니다. 연결이 취소되었습니다.
Unduhan dimulai. Progres dapat dilihat di notifikasi Android.|Download started. Check Android notifications for progress.|下载已开始。请在 Android 通知中查看进度。|ダウンロードを開始しました。進行状況は Android の通知で確認できます。|다운로드를 시작했습니다. 진행 상황은 Android 알림에서 확인할 수 있습니다.
Android menolak akses ke statistik jaringan:|Android denied access to network statistics:|Android 拒绝访问网络统计信息：|Android がネットワーク統計へのアクセスを拒否しました:|Android가 네트워크 통계 접근을 거부함:
Statistik jaringan tidak dapat dimuat:|Could not load network statistics:|无法加载网络统计信息：|ネットワーク統計を読み込めません:|네트워크 통계를 불러올 수 없음:
izin tidak tersedia.|permission unavailable.|权限不可用。|権限を利用できません。|권한을 사용할 수 없습니다.
kesalahan tidak diketahui.|unknown error.|未知错误。|不明なエラー。|알 수 없는 오류.
Statistik untuk UID aplikasi biasanya tersedia tanpa akses tambahan. Jika perangkat membatasi akses ini, aktifkan Usage Access lalu perbarui.|App UID statistics are usually available without extra access. If your device restricts access, enable Usage Access and refresh.|通常无需额外权限即可查看应用 UID 统计信息。如果设备限制了访问，请启用 Usage Access 并刷新。|通常、アプリ UID の統計に追加のアクセス権は不要です。端末で制限されている場合は Usage Access を有効にして更新してください。|일반적으로 앱 UID 통계에는 추가 접근 권한이 필요하지 않습니다. 기기에서 접근이 제한되면 Usage Access를 켜고 새로고침하세요.
hari ini|today|今天|今日|오늘
bulan ini|this month|本月|今月|이번 달
Wi-Fi|Wi-Fi|Wi-Fi|Wi-Fi|Wi-Fi
Semua|All|全部|すべて|전체
Server aktif|Server running|服务器正在运行|サーバー稼働中|서버 실행 중
Server berhenti|Server stopped|服务器已停止|サーバー停止|서버 중지됨
Tunnel belum dijalankan|Tunnel is not running|Tunnel 尚未启动|Tunnel は起動していません|Tunnel이 실행되고 있지 않습니다
Mengambil token Cloudflare dari Vault.|Retrieving Cloudflare token from Vault.|正在从 Vault 获取 Cloudflare 令牌。|Vault から Cloudflare トークンを取得しています。|Vault에서 Cloudflare 토큰을 가져오는 중입니다.
Tunnel terhubung ke Cloudflare.|Tunnel connected to Cloudflare.|Tunnel 已连接到 Cloudflare。|Tunnel が Cloudflare に接続しました。|Tunnel이 Cloudflare에 연결되었습니다.
Tunnel berhenti.|Tunnel stopped.|Tunnel 已停止。|Tunnel が停止しました。|Tunnel이 중지되었습니다.
CLOUDFLARE_TUNNEL_TOKEN belum tersedia.|CLOUDFLARE_TUNNEL_TOKEN is not available.|CLOUDFLARE_TUNNEL_TOKEN 尚不可用。|CLOUDFLARE_TUNNEL_TOKEN を利用できません。|CLOUDFLARE_TUNNEL_TOKEN을 사용할 수 없습니다.
Executable Cloudflare Tunnel Android ARM64 tidak tersedia di APK.|The Cloudflare Tunnel Android ARM64 executable is not included in the APK.|APK 中未包含 Cloudflare Tunnel Android ARM64 可执行文件。|Cloudflare Tunnel Android ARM64 の実行ファイルが APK に含まれていません。|APK에 Cloudflare Tunnel Android ARM64 실행 파일이 포함되어 있지 않습니다.
Executable Cloudflare Tunnel tidak memiliki izin untuk dijalankan.|The Cloudflare Tunnel executable does not have permission to run.|Cloudflare Tunnel 可执行文件没有运行权限。|Cloudflare Tunnel の実行ファイルに実行権限がありません。|Cloudflare Tunnel 실행 파일에 실행 권한이 없습니다.
Server aktif - berjalan di latar belakang|Server running in the background|服务器正在后台运行|サーバーはバックグラウンドで稼働中|서버가 백그라운드에서 실행 중
Tidak ada aplikasi yang dapat membagikan tautan.|No app is available to share the link.|没有可用于分享链接的应用。|リンクを共有できるアプリがありません。|링크를 공유할 앱이 없습니다.
Tidak dapat menghentikan server:|Could not stop the server:|无法停止服务器：|サーバーを停止できません:|서버를 중지할 수 없음:
NetworkStatsManager tidak tersedia pada perangkat ini.|NetworkStatsManager is unavailable on this device.|此设备上没有 NetworkStatsManager。|この端末では NetworkStatsManager を利用できません。|이 기기에서 NetworkStatsManager를 사용할 수 없습니다.
Notifikasi Dulpansr Drive aktif.|Dulpansr Drive notifications are enabled.|Dulpansr Drive 通知已启用。|Dulpansr Drive の通知が有効です。|Dulpansr Drive 알림이 활성화되었습니다.
Aktifkan notifikasi aplikasi agar status server terlihat.|Enable app notifications to see the server status.|启用应用通知以查看服务器状态。|サーバーの状態を確認するにはアプリの通知を有効にしてください。|서버 상태를 확인하려면 앱 알림을 켜세요.
Aktifkan notifikasi agar server berjalan dengan indikator latar belakang.|Enable notifications to run the server with a background indicator.|启用通知以在后台运行服务器并显示状态指示器。|通知を有効にして、バックグラウンドインジケーター付きでサーバーを実行してください。|알림을 켜서 백그라운드 표시기와 함께 서버를 실행하세요.
Izin notifikasi diperlukan agar server dapat berjalan dengan indikator aktif.|Notification permission is required to run the server with an active indicator.|服务器需要通知权限才能显示运行状态。|サーバーの稼働状態を表示するには通知権限が必要です。|서버 실행 상태를 표시하려면 알림 권한이 필요합니다.
Server belum memberi status berjalan. Periksa status koneksi.|The server has not reported a running state. Check the connection status.|服务器尚未报告正在运行。请检查连接状态。|サーバーが稼働状態を報告していません。接続状態を確認してください。|서버가 실행 중 상태를 보고하지 않았습니다. 연결 상태를 확인하세요.
Pengaturan disimpan & Environment berhasil disinkronkan.|Settings saved and Environment synced successfully.|设置已保存并成功同步 Environment。|設定を保存し、Environment を同期しました。|설정을 저장하고 Environment를 동기화했습니다.
Pengaturan pulih. Periksa izin memori dan masukkan kembali ENV_VAULT_KEY.|Settings restored. Check storage permissions and enter ENV_VAULT_KEY again.|设置已恢复。请检查存储权限并重新输入 ENV_VAULT_KEY。|設定を復元しました。ストレージ権限を確認し、ENV_VAULT_KEY を再入力してください。|설정을 복원했습니다. 저장소 권한을 확인하고 ENV_VAULT_KEY를 다시 입력하세요.
Pilih folder penyimpanan terlebih dahulu.|Choose a storage folder first.|请先选择存储文件夹。|先に保存先フォルダーを選択してください。|먼저 저장 폴더를 선택하세요.
Izin folder sudah tidak aktif. Pilih ulang folder penyimpanan.|Folder permission is no longer active. Select the storage folder again.|文件夹权限已失效。请重新选择存储文件夹。|フォルダーの権限が無効です。保存先フォルダーを選び直してください。|폴더 권한이 만료되었습니다. 저장 폴더를 다시 선택하세요.
Folder penyimpanan tidak dapat dibuka. Pilih ulang folder.|Could not open the storage folder. Select it again.|无法打开存储文件夹。请重新选择。|保存先フォルダーを開けません。選び直してください。|저장 폴더를 열 수 없습니다. 다시 선택하세요.
Aktifkan Izinkan akses sebelum menjalankan server.|Enable Allow access before starting the server.|启动服务器前请启用“允许访问”。|サーバーを起動する前に「アクセスを許可」を有効にしてください。|서버를 시작하기 전에 접근 허용을 켜세요.
Pilih memori penyimpanan terlebih dahulu.|Choose a storage device first.|请先选择存储设备。|先にストレージを選択してください。|먼저 저장공간을 선택하세요.
Tidak ada memori yang dapat dibaca atau ditulis.|No storage is readable or writable.|没有可读写的存储设备。|読み書きできるストレージがありません。|읽거나 쓸 수 있는 저장소가 없습니다.
Memori yang dipilih tidak tersedia. Pilih memori yang terpasang.|The selected storage is unavailable. Choose a connected device.|所选存储设备不可用。请选择已连接的设备。|選択したストレージを利用できません。接続中のデバイスを選択してください。|선택한 저장소를 사용할 수 없습니다. 연결된 저장소를 선택하세요.
Memori yang dipilih tidak dapat dibaca atau ditulis.|The selected storage is not readable or writable.|所选存储设备不可读写。|選択したストレージを読み書きできません。|선택한 저장소를 읽거나 쓸 수 없습니다.
Folder terpilih tidak memiliki izin baca dan tulis. Pilih folder lain.|The selected folder does not have read and write access. Choose another folder.|所选文件夹没有读写权限。请选择其他文件夹。|選択したフォルダーに読み書き権限がありません。別のフォルダーを選択してください。|선택한 폴더에 읽기 및 쓰기 권한이 없습니다. 다른 폴더를 선택하세요.
Pilih folder tertentu untuk memberikan akses penyimpanan.|Choose a specific folder to grant storage access.|请选择一个文件夹以授予存储访问权限。|ストレージアクセスを許可するフォルダーを選択してください。|저장소 접근 권한을 부여할 폴더를 선택하세요.
Folder penyimpanan dipilih.|Storage folder selected.|已选择存储文件夹。|保存先フォルダーを選択しました。|저장 폴더를 선택했습니다.
Semua memori yang terpasang dipilih.|All connected storage selected.|已选择所有已连接存储。|接続中のすべてのストレージを選択しました。|연결된 모든 저장소를 선택했습니다.
Server sedang dimulai.|Server is starting.|服务器正在启动。|サーバーを起動しています。|서버를 시작하는 중입니다.
Server sedang berjalan.|Server is running.|服务器正在运行。|サーバーは稼働中です。|서버가 실행 중입니다.
Server dihentikan; notifikasi akan dihapus.|Server stopped; the notification will be removed.|服务器已停止；通知将被移除。|サーバーを停止しました。通知を削除します。|서버가 중지되었습니다. 알림이 삭제됩니다.
Server dihentikan. Silakan pilih memori penyimpanan.|Server stopped. Select a storage device.|服务器已停止。请选择存储设备。|サーバーを停止しました。ストレージを選択してください。|서버가 중지되었습니다. 저장공간을 선택하세요.
Aktifkan notifikasi untuk menjalankan server dengan indikator latar belakang.|Enable notifications to run the server with a background indicator.|启用通知以在后台运行服务器并显示状态指示器。|通知を有効にして、バックグラウンドインジケーター付きでサーバーを実行してください。|알림을 켜서 백그라운드 표시기와 함께 서버를 실행하세요.
Akses penyimpanan penuh aktif.|Full storage access is enabled.|完整存储访问权限已启用。|すべてのストレージへのアクセスが有効です。|전체 저장소 접근이 활성화되었습니다.
Akses penuh belum diberikan; Anda masih dapat memilih folder lewat SAF.|Full access has not been granted; you can still choose a folder through SAF.|尚未授予完整访问权限；您仍可以通过 SAF 选择文件夹。|フルアクセスは許可されていませんが、SAF からフォルダーを選択できます。|전체 접근 권한은 허용되지 않았지만 SAF에서 폴더를 선택할 수 있습니다.
Cadangan pengaturan berhasil disimpan.|Settings backup saved successfully.|设置备份已成功保存。|設定のバックアップを保存しました。|설정 백업을 저장했습니다.
Akses memori ditolak:|Storage access denied:|存储访问被拒绝：|ストレージアクセスが拒否されました:|저장소 접근이 거부됨:
Akses penyimpanan ditolak:|Storage access denied:|存储访问被拒绝：|ストレージアクセスが拒否されました:|저장소 접근이 거부됨:
Pilih lokasi memori|Choose a storage location|选择存储位置|保存先を選択|저장 위치 선택
Pilihan folder SAF (aktif)|SAF folder selected|已选择 SAF 文件夹|SAF フォルダーを選択中|SAF 폴더 선택됨
Memori Perangkat|Device storage|设备存储|端末ストレージ|기기 저장소
Folder penyimpanan SAF|SAF storage folder|SAF 存储文件夹|SAF 保存先フォルダー|SAF 저장 폴더
Tidak ada memori terhubung|No storage connected|没有连接存储设备|ストレージが接続されていません|연결된 저장소가 없습니다
""".trimIndent()
    .lineSequence()
    .filter(String::isNotBlank)
    .associate { row ->
        val columns = row.split('|', limit = 5)
        require(columns.size == 5) { "Invalid localization row: $row" }
        columns[0] to mapOf(
            AppLanguage.ENGLISH to columns[1],
            AppLanguage.CHINESE to columns[2],
            AppLanguage.JAPANESE to columns[3],
            AppLanguage.KOREAN to columns[4],
        )
    }

private fun localizeIndonesianDate(text: String, language: AppLanguage): String =
    Regex("""(\d{1,2}) Desember (\d{4})""").replace(text) { match ->
        val day = match.groupValues[1]
        val year = match.groupValues[2]
        when (language) {
            AppLanguage.ENGLISH -> "December $day, $year"
            AppLanguage.CHINESE -> "${year}年12月${day}日"
            AppLanguage.JAPANESE -> "${year}年12月${day}日"
            AppLanguage.KOREAN -> "${year}년 12월 ${day}일"
            AppLanguage.INDONESIAN -> match.value
        }
    }.replace(
        "Dalam pengembangan",
        when (language) {
            AppLanguage.ENGLISH -> "In development"
            AppLanguage.CHINESE -> "开发中"
            AppLanguage.JAPANESE -> "開発中"
            AppLanguage.KOREAN -> "개발 중"
            AppLanguage.INDONESIAN -> "Dalam pengembangan"
        },
    )

internal fun localizeUiText(text: String, language: AppLanguage): String {
    if (language == AppLanguage.INDONESIAN) return text
    if ('\n' in text) {
        return text.lineSequence().joinToString("\n") { localizeUiText(it, language) }
    }
    translations[text]?.get(language)?.let { return it }
    return when {
        text.startsWith("Terakhir diperbarui ") -> {
            "${translations.getValue("Terakhir diperbarui").getValue(language)} ${
                localizeIndonesianDate(text.substringAfter("Terakhir diperbarui "), language)
            }"
        }
        "Desember" in text -> localizeIndonesianDate(text, language)
        text.startsWith("Gagal memulai server:") -> {
            val prefix = when (language) {
                AppLanguage.ENGLISH -> "Failed to start server:"
                AppLanguage.CHINESE -> "启动服务器失败："
                AppLanguage.JAPANESE -> "サーバーの起動に失敗しました:"
                AppLanguage.KOREAN -> "서버 시작 실패:"
                AppLanguage.INDONESIAN -> "Gagal memulai server:"
            }
            "$prefix ${text.substringAfter(':').trim()}"
        }
        text.startsWith("Gagal memuat aplikasi:") -> {
            val prefix = when (language) {
                AppLanguage.ENGLISH -> "Failed to load apps:"
                AppLanguage.CHINESE -> "加载应用失败："
                AppLanguage.JAPANESE -> "アプリの読み込みに失敗しました:"
                AppLanguage.KOREAN -> "앱을 불러오지 못했습니다:"
                AppLanguage.INDONESIAN -> "Gagal memuat aplikasi:"
            }
            "$prefix ${text.substringAfter(':').trim()}"
        }
        text.startsWith("Gagal membagikan APK:") ||
            text.startsWith("Gagal mengekspor APK:") ||
            text.startsWith("Gagal menyimpan ikon:") ||
            text.startsWith("Info aplikasi tidak dapat dibuka:") ||
            text.startsWith("Tidak dapat menghentikan server:") ||
            text.startsWith("Browser tidak tersedia:") ||
                text.startsWith("Unduhan tidak dapat dimulai:") ||
                text.startsWith("Pengaturan Usage Access tidak dapat dibuka:") ||
                text.startsWith("Pengaturan notifikasi tidak dapat dibuka:") ||
                text.startsWith("Pengaturan izin tidak dapat dibuka:") ||
                text.startsWith("Izin folder tidak dapat disimpan:") ||
                text.startsWith("Gagal menyimpan cadangan:") ||
                text.startsWith("Gagal memulihkan cadangan:") ||
                text.startsWith("Pengaturan disimpan, namun sync gagal:") -> {
            val prefix = when {
                text.startsWith("Gagal membagikan APK:") -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to share APK:"
                    AppLanguage.CHINESE -> "分享 APK 失败："
                    AppLanguage.JAPANESE -> "APK の共有に失敗しました:"
                    AppLanguage.KOREAN -> "APK 공유 실패:"
                    AppLanguage.INDONESIAN -> "Gagal membagikan APK:"
                }
                text.startsWith("Gagal mengekspor APK:") -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to export APK:"
                    AppLanguage.CHINESE -> "导出 APK 失败："
                    AppLanguage.JAPANESE -> "APK のエクスポートに失敗しました:"
                    AppLanguage.KOREAN -> "APK 내보내기 실패:"
                    AppLanguage.INDONESIAN -> "Gagal mengekspor APK:"
                }
                text.startsWith("Gagal menyimpan ikon:") -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to save icon:"
                    AppLanguage.CHINESE -> "保存图标失败："
                    AppLanguage.JAPANESE -> "アイコンの保存に失敗しました:"
                    AppLanguage.KOREAN -> "아이콘 저장 실패:"
                    AppLanguage.INDONESIAN -> "Gagal menyimpan ikon:"
                }
                text.startsWith("Info aplikasi tidak dapat dibuka:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not open app info:"
                    AppLanguage.CHINESE -> "无法打开应用信息："
                    AppLanguage.JAPANESE -> "アプリ情報を開けません:"
                    AppLanguage.KOREAN -> "앱 정보를 열 수 없음:"
                    AppLanguage.INDONESIAN -> "Info aplikasi tidak dapat dibuka:"
                }
                text.startsWith("Tidak dapat menghentikan server:") -> translations.getValue("Tidak dapat menghentikan server:").getValue(language)
                text.startsWith("Browser tidak tersedia:") -> when (language) {
                    AppLanguage.ENGLISH -> "Browser unavailable:"
                    AppLanguage.CHINESE -> "浏览器不可用："
                    AppLanguage.JAPANESE -> "ブラウザーを利用できません:"
                    AppLanguage.KOREAN -> "브라우저를 사용할 수 없음:"
                    AppLanguage.INDONESIAN -> "Browser tidak tersedia:"
                }
                text.startsWith("Pengaturan Usage Access tidak dapat dibuka:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not open Usage Access settings:"
                    AppLanguage.CHINESE -> "无法打开 Usage Access 设置："
                    AppLanguage.JAPANESE -> "Usage Access の設定を開けません:"
                    AppLanguage.KOREAN -> "Usage Access 설정을 열 수 없음:"
                    AppLanguage.INDONESIAN -> "Pengaturan Usage Access tidak dapat dibuka:"
                }
                text.startsWith("Pengaturan notifikasi tidak dapat dibuka:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not open notification settings:"
                    AppLanguage.CHINESE -> "无法打开通知设置："
                    AppLanguage.JAPANESE -> "通知設定を開けません:"
                    AppLanguage.KOREAN -> "알림 설정을 열 수 없음:"
                    AppLanguage.INDONESIAN -> "Pengaturan notifikasi tidak dapat dibuka:"
                }
                text.startsWith("Pengaturan izin tidak dapat dibuka:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not open permission settings:"
                    AppLanguage.CHINESE -> "无法打开权限设置："
                    AppLanguage.JAPANESE -> "権限設定を開けません:"
                    AppLanguage.KOREAN -> "권한 설정을 열 수 없음:"
                    AppLanguage.INDONESIAN -> "Pengaturan izin tidak dapat dibuka:"
                }
                text.startsWith("Izin folder tidak dapat disimpan:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not save folder permission:"
                    AppLanguage.CHINESE -> "无法保存文件夹权限："
                    AppLanguage.JAPANESE -> "フォルダー権限を保存できません:"
                    AppLanguage.KOREAN -> "폴더 권한을 저장할 수 없음:"
                    AppLanguage.INDONESIAN -> "Izin folder tidak dapat disimpan:"
                }
                text.startsWith("Gagal menyimpan cadangan:") -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to save backup:"
                    AppLanguage.CHINESE -> "保存备份失败："
                    AppLanguage.JAPANESE -> "バックアップを保存できません:"
                    AppLanguage.KOREAN -> "백업 저장 실패:"
                    AppLanguage.INDONESIAN -> "Gagal menyimpan cadangan:"
                }
                text.startsWith("Gagal memulihkan cadangan:") -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to restore backup:"
                    AppLanguage.CHINESE -> "恢复备份失败："
                    AppLanguage.JAPANESE -> "バックアップを復元できません:"
                    AppLanguage.KOREAN -> "백업 복원 실패:"
                    AppLanguage.INDONESIAN -> "Gagal memulihkan cadangan:"
                }
                text.startsWith("Pengaturan disimpan, namun sync gagal:") -> when (language) {
                    AppLanguage.ENGLISH -> "Settings saved, but sync failed:"
                    AppLanguage.CHINESE -> "设置已保存，但同步失败："
                    AppLanguage.JAPANESE -> "設定を保存しましたが、同期に失敗しました:"
                    AppLanguage.KOREAN -> "설정을 저장했지만 동기화에 실패했습니다:"
                    AppLanguage.INDONESIAN -> "Pengaturan disimpan, namun sync gagal:"
                }
                else -> when (language) {
                    AppLanguage.ENGLISH -> "Could not start download:"
                    AppLanguage.CHINESE -> "无法开始下载："
                    AppLanguage.JAPANESE -> "ダウンロードを開始できません:"
                    AppLanguage.KOREAN -> "다운로드를 시작할 수 없음:"
                    AppLanguage.INDONESIAN -> "Unduhan tidak dapat dimulai:"
                }
            }
            "$prefix ${text.substringAfter(':').trim()}"
        }
        text.startsWith("Akses memori ditolak:") ||
            text.startsWith("Akses penyimpanan ditolak:") ||
            text.startsWith("Kapasitas tidak dapat dibaca:") ||
            text.startsWith("Lokasi penyimpanan tidak valid:") ||
            text.startsWith("Izin folder tidak aktif:") -> {
            val prefix = text.substringBefore(':') + ":"
            val localizedPrefix = translations[prefix]?.get(language) ?: prefix
            "$localizedPrefix ${text.substringAfter(':').trim()}"
        }
        text.startsWith("FTP aktif di ") -> {
            val prefix = when (language) {
                AppLanguage.ENGLISH -> "FTP active at"
                AppLanguage.CHINESE -> "FTP 已在以下地址启动："
                AppLanguage.JAPANESE -> "FTP 稼働中:"
                AppLanguage.KOREAN -> "FTP 실행 주소:"
                AppLanguage.INDONESIAN -> "FTP aktif di"
            }
            "$prefix ${text.removePrefix("FTP aktif di ").trim()}"
        }
        text.startsWith("Tunnel gagal:") || text.startsWith("Tunnel keluar dengan kode ") -> {
            val isFailure = text.startsWith("Tunnel gagal:")
            val prefix = if (isFailure) {
                when (language) {
                    AppLanguage.ENGLISH -> "Tunnel failed:"
                    AppLanguage.CHINESE -> "Tunnel 失败："
                    AppLanguage.JAPANESE -> "Tunnel に失敗しました:"
                    AppLanguage.KOREAN -> "Tunnel 실패:"
                    AppLanguage.INDONESIAN -> "Tunnel gagal:"
                }
            } else {
                when (language) {
                    AppLanguage.ENGLISH -> "Tunnel exited with code"
                    AppLanguage.CHINESE -> "Tunnel 已退出，代码："
                    AppLanguage.JAPANESE -> "Tunnel 終了コード:"
                    AppLanguage.KOREAN -> "Tunnel 종료 코드:"
                    AppLanguage.INDONESIAN -> "Tunnel keluar dengan kode"
                }
            }
            val suffix = if (isFailure) text.substringAfter(':').trim() else text.removePrefix("Tunnel keluar dengan kode ").trim()
            "$prefix $suffix"
        }
        text.startsWith("Tunnel akan dicoba ulang dalam ") -> {
            val delay = text.removePrefix("Tunnel akan dicoba ulang dalam ").removeSuffix(" detik.")
            when (language) {
                AppLanguage.ENGLISH -> "Tunnel will retry in $delay seconds."
                AppLanguage.CHINESE -> "Tunnel 将在 $delay 秒后重试。"
                AppLanguage.JAPANESE -> "Tunnel は $delay 秒後に再試行します。"
                AppLanguage.KOREAN -> "Tunnel이 ${delay}초 후 다시 시도합니다."
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("Aksi untuk ") -> {
            val label = text.removePrefix("Aksi untuk ")
            when (language) {
                AppLanguage.ENGLISH -> "Actions for $label"
                AppLanguage.CHINESE -> "$label 的操作"
                AppLanguage.JAPANESE -> "$label のアクション"
                AppLanguage.KOREAN -> "$label 작업"
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("Tutup versi ") || text.startsWith("Buka versi ") -> {
            val suffix = if (text.startsWith("Tutup")) "Tutup versi" else "Buka versi"
            "${translations.getValue(suffix).getValue(language)} ${text.substringAfter("versi ")}"
        }
        text.startsWith("Buka ") && text.endsWith(" di browser aplikasi") -> {
            val label = text.removePrefix("Buka ").removeSuffix(" di browser aplikasi")
            when (language) {
                AppLanguage.ENGLISH -> "Open $label in the in-app browser"
                AppLanguage.CHINESE -> "在应用内浏览器中打开 $label"
                AppLanguage.JAPANESE -> "アプリ内ブラウザーで $label を開く"
                AppLanguage.KOREAN -> "앱 내 브라우저에서 $label 열기"
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("Total ") -> {
            val period = text.substringAfter("Total ")
            val periodTranslation = translations[period.lowercase()]?.get(language)
            if (periodTranslation == null) text else {
                val prefix = when (language) {
                    AppLanguage.ENGLISH -> "Total"
                    AppLanguage.CHINESE -> "总计"
                    AppLanguage.JAPANESE -> "合計"
                    AppLanguage.KOREAN -> "합계"
                    AppLanguage.INDONESIAN -> "Total"
                }
                "$prefix $periodTranslation"
            }
        }
        text.endsWith(" disalin ke clipboard.") -> {
            val label = text.removeSuffix(" disalin ke clipboard.")
            val localizedLabel = translations[label]?.get(language) ?: label
            val suffix = when (language) {
                AppLanguage.ENGLISH -> "copied to clipboard."
                AppLanguage.CHINESE -> "已复制到剪贴板。"
                AppLanguage.JAPANESE -> "クリップボードにコピーしました。"
                AppLanguage.KOREAN -> "클립보드에 복사했습니다."
                AppLanguage.INDONESIAN -> "disalin ke clipboard."
            }
            "$localizedLabel $suffix"
        }
        text.startsWith("Semua memori terpasang (") && text.endsWith(")") -> {
            val count = text.removePrefix("Semua memori terpasang (").removeSuffix(")")
            val label = translations.getValue("Semua memori terpasang").getValue(language)
            "$label ($count)"
        }
        text.endsWith(" aplikasi terpasang") -> {
            val count = text.removeSuffix(" aplikasi terpasang")
            when (language) {
                AppLanguage.ENGLISH -> "$count installed apps"
                AppLanguage.CHINESE -> "$count 个已安装的应用"
                AppLanguage.JAPANESE -> "インストール済みアプリ $count 件"
                AppLanguage.KOREAN -> "설치된 앱 ${count}개"
                AppLanguage.INDONESIAN -> text
            }
        }
        text.contains(" hasil dari ") && text.endsWith(" aplikasi") -> {
            val parts = text.removeSuffix(" aplikasi").split(" hasil dari ", limit = 2)
            if (parts.size != 2) text else {
                when (language) {
                    AppLanguage.ENGLISH -> "${parts[0]} results of ${parts[1]} apps"
                    AppLanguage.CHINESE -> "共 ${parts[1]} 个应用中的 ${parts[0]} 个结果"
                    AppLanguage.JAPANESE -> "${parts[1]} 件中 ${parts[0]} 件"
                    AppLanguage.KOREAN -> "${parts[1]}개 중 ${parts[0]}개 결과"
                    AppLanguage.INDONESIAN -> text
                }
            }
        }
        text.startsWith("Memori Perangkat (") -> {
            val label = text.removePrefix("Memori Perangkat")
            when (language) {
                AppLanguage.ENGLISH -> "Device storage$label"
                AppLanguage.CHINESE -> "设备存储$label"
                AppLanguage.JAPANESE -> "端末ストレージ$label"
                AppLanguage.KOREAN -> "기기 저장소$label"
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("Memori ") && text.endsWith(" dipilih.") -> {
            val label = text.removePrefix("Memori ").removeSuffix(" dipilih.")
            when (language) {
                AppLanguage.ENGLISH -> "Storage $label selected."
                AppLanguage.CHINESE -> "已选择存储设备 $label。"
                AppLanguage.JAPANESE -> "ストレージ $label を選択しました。"
                AppLanguage.KOREAN -> "저장소 $label 을 선택했습니다."
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("APK utama ") && text.endsWith(" berhasil diekspor.") -> {
            val label = text.removePrefix("APK utama ").removeSuffix(" berhasil diekspor.")
            when (language) {
                AppLanguage.ENGLISH -> "Base APK for $label exported successfully."
                AppLanguage.CHINESE -> "已成功导出 $label 的基础 APK。"
                AppLanguage.JAPANESE -> "$label のベース APK をエクスポートしました。"
                AppLanguage.KOREAN -> "$label 기본 APK를 내보냈습니다."
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("Ikon ") && text.endsWith(" berhasil disimpan.") -> {
            val label = text.removePrefix("Ikon ").removeSuffix(" berhasil disimpan.")
            when (language) {
                AppLanguage.ENGLISH -> "Icon for $label saved successfully."
                AppLanguage.CHINESE -> "已成功保存 $label 的图标。"
                AppLanguage.JAPANESE -> "$label のアイコンを保存しました。"
                AppLanguage.KOREAN -> "$label 아이콘을 저장했습니다."
                AppLanguage.INDONESIAN -> text
            }
        }
        text.startsWith("Pengaturan notifikasi tidak dapat dibuka:") ||
            text.startsWith("Pengaturan izin tidak dapat dibuka:") ||
            text.startsWith("Izin folder tidak dapat disimpan:") ||
            text.startsWith("Gagal menyimpan cadangan:") ||
            text.startsWith("Gagal memulihkan cadangan:") -> {
            val prefix = when {
                text.startsWith("Pengaturan notifikasi tidak dapat dibuka:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not open notification settings:"
                    AppLanguage.CHINESE -> "无法打开通知设置："
                    AppLanguage.JAPANESE -> "通知設定を開けません:"
                    AppLanguage.KOREAN -> "알림 설정을 열 수 없음:"
                    AppLanguage.INDONESIAN -> "Pengaturan notifikasi tidak dapat dibuka:"
                }
                text.startsWith("Pengaturan izin tidak dapat dibuka:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not open permission settings:"
                    AppLanguage.CHINESE -> "无法打开权限设置："
                    AppLanguage.JAPANESE -> "権限設定を開けません:"
                    AppLanguage.KOREAN -> "권한 설정을 열 수 없음:"
                    AppLanguage.INDONESIAN -> "Pengaturan izin tidak dapat dibuka:"
                }
                text.startsWith("Izin folder tidak dapat disimpan:") -> when (language) {
                    AppLanguage.ENGLISH -> "Could not save folder permission:"
                    AppLanguage.CHINESE -> "无法保存文件夹权限："
                    AppLanguage.JAPANESE -> "フォルダー権限を保存できません:"
                    AppLanguage.KOREAN -> "폴더 권한을 저장할 수 없음:"
                    AppLanguage.INDONESIAN -> "Izin folder tidak dapat disimpan:"
                }
                text.startsWith("Gagal menyimpan cadangan:") -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to save backup:"
                    AppLanguage.CHINESE -> "保存备份失败："
                    AppLanguage.JAPANESE -> "バックアップを保存できません:"
                    AppLanguage.KOREAN -> "백업 저장 실패:"
                    AppLanguage.INDONESIAN -> "Gagal menyimpan cadangan:"
                }
                else -> when (language) {
                    AppLanguage.ENGLISH -> "Failed to restore backup:"
                    AppLanguage.CHINESE -> "恢复备份失败："
                    AppLanguage.JAPANESE -> "バックアップを復元できません:"
                    AppLanguage.KOREAN -> "백업 복원 실패:"
                    AppLanguage.INDONESIAN -> "Gagal memulihkan cadangan:"
                }
            }
            "$prefix ${text.substringAfter(':').trim()}"
        }
        text.startsWith("Android menolak akses ke statistik jaringan:") ||
            text.startsWith("Statistik jaringan tidak dapat dimuat:") -> {
            val originalPrefix = text.substringBefore(':')
            val prefix = translations["$originalPrefix:"]?.get(language) ?: originalPrefix
            "$prefix ${text.substringAfter(':').trim()}"
        }
        text.startsWith("Meminta autentikasi") || " meminta autentikasi" in text -> {
            val host = text.substringBefore(" meminta autentikasi")
            val authDetails = text.substringAfter(" meminta autentikasi", "").removeSuffix(".")
            val realm = authDetails.removePrefix(" ").removeSurrounding("(", ")")
            val realmSuffix = if (realm.isBlank()) "" else " ($realm)"
            when (language) {
                AppLanguage.ENGLISH -> "$host requires authentication$realmSuffix."
                AppLanguage.CHINESE -> "$host 需要身份验证$realmSuffix。"
                AppLanguage.JAPANESE -> "$host には認証が必要です$realmSuffix。"
                AppLanguage.KOREAN -> "$host 인증이 필요합니다$realmSuffix."
                AppLanguage.INDONESIAN -> text
            }
        }
        else -> text
    }
}

@Composable
internal fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    style: TextStyle = LocalTextStyle.current,
) {
    MaterialText(
        text = localizeUiText(text, LocalAppLanguage.current),
        modifier = modifier,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        style = style,
    )
}

@Composable
internal fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    style: TextStyle = LocalTextStyle.current,
) {
    val language = LocalAppLanguage.current
    MaterialText(
        text = if (language == AppLanguage.INDONESIAN) {
            text
        } else {
            AnnotatedString(localizeUiText(text.text, language))
        },
        modifier = modifier,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        style = style,
    )
}
