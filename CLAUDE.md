# CLAUDE.md

이 파일은 이 저장소에서 작업하는 Claude Code(claude.ai/code)를 위한 지침이다.

## 제품

SubNote는 개인 구독 관리 앱이다(넷플릭스, 유튜브 프리미엄 등). 사용자가 구독을 등록하면
월 지출을 보여주고, 결제일 전에 알림을 준다. 모든 데이터는 사용자가 직접 입력하고
기기 안에만 저장한다. 서버는 없다.

MVP 범위 (이 목록 밖의 기능은 승인된 명세가 먼저 있어야 한다):
- 내장 서비스 카탈로그 (`app/src/main/assets/catalog.json`)
- 구독 등록 / 수정 / 삭제
- 다음 결제일 계산
- 월 지출 합계
- 결제일 전 알림 (WorkManager)
  - 알림 설정 화면: 구독 목록 화면에서 들어가며, 앱 전체 알림 켜기/끄기와 알림 시점을 정한다
    (`docs/specs/003-billing-reminder.md`)

## 작업 규칙

- **명세 없이 기능을 구현하지 않는다.** 명세는 `docs/specs/NNN-<이름>.md`에 있으며,
  사람이 승인한 뒤에만 구현을 시작한다. 작업에 명세가 없으면 멈추고 그 사실을 알린다.
- 명세의 완료 조건이 요구하는 것만 구현한다. 명세에 없는 기능, 화면, 설정을 추가하지 않는다.
  떠오른 아이디어는 최종 보고의 "후속 제안" 항목에 적는다.
- 구현 중에는 `docs/specs/` 아래 파일을 수정하지 않는다. 명세가 틀렸거나 모호해 보이면
  멈추고 보고한다.
- `docs/harness-log.md`는 사람이 관리한다. 수정하지 않는다.

## 완료 기준

저장소 루트에서 아래 명령이 모두 통과해야 작업이 끝난 것이다.

```bash
./gradlew testDebugUnitTest
./gradlew lint
./gradlew assembleDebug
```

새 도메인 로직에는 반드시 단위 테스트를 함께 작성한다. 실패하거나 건너뛴 테스트가 있는 상태로
완료를 보고하지 않는다. 통과시키려고 기존 테스트를 삭제하거나 약하게 고치지 않는다.

## 도메인 규칙

- **금액은 원 단위 `Long`이다.** 중간 계산을 포함해 금액에 `Float`이나 `Double`을 쓰지 않는다.
  반올림은 연간·주간 금액을 월 금액으로 환산할 때만, 결제 계산기 안에서만 한다.
- **계산으로 얻는 값은 저장하지 않는다.** 다음 결제일, 월 합계, 연 합계는 읽을 때마다 계산한다.
  이런 필드를 Room 엔티티에 추가하지 않는다.
- **결제일 계산은 한 곳에서만 한다:** `domain/billing/BillingCalculator.kt`에 `java.time.LocalDate`를
  쓰는 순수 함수로 작성한다. UI, ViewModel, DAO는 이것을 호출하기만 하고 직접 날짜를 계산하지 않는다.
- "오늘"은 주입받은 `java.time.Clock`으로 얻는다. `Clock` 없이 `LocalDate.now()`를 쓰지 않는다.
  그래야 날짜 로직을 테스트할 수 있다.
- 결제 계산기가 처리하고 테스트해야 하는 경우: 짧은 달의 29~31일 결제일(말일로 맞춤), 윤년,
  연간 요금제, 주간 요금제.

## 보안과 개인정보

- 카드번호나 결제 계좌 식별 번호를 저장하거나, 로그로 남기거나, 화면에 표시하지 않는다.
  결제 수단은 자유 텍스트 라벨만 쓴다(예: "신한카드").
- 어떤 빌드 타입에서도 사용자의 구독 데이터를 로그로 출력하지 않는다(`Log.*`, `println`).
- MVP에서는 네트워크를 쓰지 않는다. 승인된 명세 없이 `INTERNET` 권한이나 네트워크 라이브러리를
  추가하지 않는다.
- 소스 코드나 커밋되는 파일에 비밀 값이나 API 키를 넣지 않는다.

## 아키텍처

단일 모듈이며, `dev.ywjang.subnote` 아래를 레이어별 패키지로 나눈다.

- `ui/` — Compose 화면과 ViewModel. 화면은 Room이나 카탈로그에 직접 접근하지 않는다.
- `domain/` — 순수 Kotlin: 모델과 `BillingCalculator`. 안드로이드 import 금지.
- `data/` — Room 데이터베이스, DAO, 엔티티, 카탈로그 로더, 저장소(Repository).

Room 규칙: 스키마를 내보낸다(`room.schemaLocation`). 스키마를 바꿀 때마다 마이그레이션과
마이그레이션 테스트를 함께 작성한다. `fallbackToDestructiveMigration`은 절대 쓰지 않는다.

## 명령어

모든 명령은 저장소 루트에서 Gradle wrapper로 실행한다.

```bash
./gradlew assembleDebug            # 디버그 APK 빌드
./gradlew installDebug             # 빌드 후 연결된 기기/에뮬레이터에 설치
./gradlew build                    # lint와 단위 테스트를 포함한 전체 빌드
 
./gradlew test                     # 전체 JVM 단위 테스트
./gradlew testDebugUnitTest        # 디버그 variant JVM 단위 테스트
./gradlew testDebugUnitTest --tests "dev.ywjang.subnote.ExampleUnitTest"              # 클래스 하나
./gradlew testDebugUnitTest --tests "dev.ywjang.subnote.ExampleUnitTest.addition_isCorrect"  # 테스트 하나
 
./gradlew connectedDebugAndroidTest  # 계측 테스트 (실행 중인 기기/에뮬레이터 필요)
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.ywjang.subnote.ExampleInstrumentedTest
 
./gradlew lint                     # Android Lint, 리포트는 app/build/reports/lint-results-*.html
./gradlew clean
```

ktlint/detekt/spotless는 아직 설정되지 않았다. 정적 분석은 Android Lint뿐이다.
`local.properties`(SDK 경로)는 gitignore 대상이며 기기마다 다르다.

## 빌드 설정

단일 Gradle 모듈(`:app`), Kotlin DSL을 쓴다. **모든 의존성과 플러그인 버전은
`gradle/libs.versions.toml`에 선언한다.** 의존성은 여기서 추가하거나 버전을 올리고,
`app/build.gradle.kts`에서는 `libs.*`로 참조한다. 좌표를 하드코딩하지 않는다.

- Gradle 8.13, AGP 8.11.2, Kotlin 2.0.21
- `compileSdk`/`targetSdk` 36, `minSdk` 26 — 26~36 사이에 추가된 API는 버전 분기가 필요하다
- AndroidX 라이브러리는 AGP 8.11.2·compileSdk 36과 호환되는 버전까지만 쓴다. 그래서
  `core-ktx`는 1.17.0, `lifecycle-*`는 2.9.4에 고정했다(1.19.0·2.11.0부터 AGP 9.1·compileSdk 37
  필요). 새 의존성을 추가하거나 버전을 올릴 때도 이 조건을 확인하고, 이보다 올려야 하면
  AGP·compileSdk 업그레이드를 먼저 사람과 합의한다
- Java/Kotlin JVM 타깃 11
- Compose는 `kotlin-compose` 컴파일러 플러그인과 Compose BOM을 쓴다. Compose 아티팩트 버전은
  BOM에서 오므로 카탈로그 항목에 일부러 버전을 적지 않았다
- `settings.gradle.kts`에 `FAIL_ON_PROJECT_REPOS`가 설정되어 있다. 저장소는 모듈 빌드 파일이 아니라
  여기서 한 번에 선언한다
- release 빌드 타입은 현재 `isMinifyEnabled = false`이고 서명 설정이 없다

## 코드 구조

현재 프로젝트는 손대지 않은 Compose "Empty Activity" 템플릿이다. `MainActivity`가 `Greeting`
컴포저블을 그리고, 테스트 파일 두 개는 자동 생성된 예시다. 교체될 뼈대로 취급한다.

`MainActivity`가 유일한 액티비티이자 런처 진입점이다. `ui/theme/`에 Material 3 테마가 있다
(`Theme.kt`의 `SubNoteTheme`, `Color.kt`의 색상, `Type.kt`의 타이포그래피). `SubNoteTheme`은
Android 12 이상에서 다이내믹 컬러를 우선 쓰므로, 색상은 하드코딩하지 말고
`MaterialTheme.colorScheme`에서 읽는다. `MainActivity`가 `enableEdgeToEdge()`를 호출하므로,
화면은 `Scaffold`의 inner padding(또는 window insets)을 반영해서 시스템 바 아래로 그려지지 않게 한다.
 