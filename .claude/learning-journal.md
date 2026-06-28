# Codebase Learning Journal

> This journal tracks your understanding of the codebase. Codex updates it
> during learning sessions to maintain continuity across conversations.

## Focus & Goals

- **setup_done**: true
- **Primary goal**: Learn Kotlin Multiplatform through this RSS Reader sample.
- **Interested in**: How `shared/` exposes cross-platform business logic and UI patterns to Android, iOS, and desktop.
- **Background**: 5 years as an iOS engineer; familiar with Swift and SwiftUI; not assuming Objective-C knowledge.
- **Learning style**: Socratic flow: question -> prediction -> inspect real code -> explain with Swift/SwiftUI analogies -> small exercise.

## Concept Mastery Map

### 🟢 Confident

### 🟡 Learning

- KMP module responsibility map - predicted that model/network are shared and iOS entry/UI are native; discovered state management is also shared while iOS wraps it for SwiftUI.
- Redux-style state flow - traced a SwiftUI refresh intent from `MainFeedView` through `ObservableFeedStore.dispatch` into the shared Kotlin `FeedStore.dispatch`; correctly identified that `FeedStore` owns the `progress = true` state change.

### 🔴 Need to Explore

- Kotlin vs Swift syntax differences
- KMP source sets
- How `shared` becomes usable from iOS
- Compose Multiplatform vs SwiftUI
- Ktor network layer
- Serialization
- MultiplatformSettings persistence
- Platform-specific implementations behind common APIs

## Open Questions

- [x] Where does `progress` return to `false` after a refresh completes or fails? Resolved 2026-06-27: `FeedAction.Data` and `FeedAction.Error` both return a new `FeedState` with `progress = false` when the store is currently loading.
- [ ] Would `FeedState.progress` be clearer as `isLoading`? The learner identified that the Boolean represents loading state rather than progress amount.

## Spaced Review Queue

- [ ] SwiftUI intent to KMP `FeedStore.dispatch` flow (review by: 2026-06-30) - 2nd review

## Aha Moments

### 2026-06-25: Intent becomes Action

The learner mapped SwiftUI user intent to a shared KMP state holder. In this project the shared state holder is named `FeedStore`, and intents are modeled as `FeedAction` values sent through `dispatch`.

### 2026-06-26: Shared store owns loading state

The learner correctly predicted that tapping refresh does not directly mutate state in SwiftUI. SwiftUI emits `FeedAction.Refresh`, the iOS wrapper forwards it, and the shared Kotlin `FeedStore.dispatch` changes `progress` to `true`.

### 2026-06-27: Loading completion actions

The learner correctly predicted that successful and failed network requests are converted back into store actions, and that the reducer clears loading state in both paths. They also noticed `progress: Boolean` reads like a poor name for what is really an `isLoading` flag.

### 2026-06-27: Reducer is inline in FeedStore

The learner connected the sample's Redux-style store to TCA. In this codebase there is no separate `FeedReducer` type; the reducer logic is embedded in `FeedStore.dispatch`, especially the `when (action)` block that computes `newState`. Coroutine launches inside the same method act like effects, but this is less separated than TCA's reducer/effect model.

## Session Log

### 2026-06-25

- **Explored**: Started learning setup for the KMP RSS Reader sample.
- **Learned**: Data models and network loading live in `shared/commonMain`; Redux-style state also lives in shared code; iOS has a SwiftUI entry point and native views that wrap the shared store.
- **Struggled with**: Not yet.
- **Next**: Trace how `FeedAction.Refresh` travels from SwiftUI into the shared `FeedStore`.

### 2026-06-26

- **Explored**: Traced the refresh action from `MainFeedView.map` to `ObservableFeedStore.dispatch` and then to `FeedStore.dispatch`.
- **Learned**: `MainFeedView` only turns UI events into `FeedAction.Refresh`; `ObservableFeedStore` is a SwiftUI-compatible bridge; the shared Kotlin `FeedStore` is the source of truth that sets `progress = true`.
- **Struggled with**: Not yet.
- **Next**: Trace the `FeedAction.Data` and `FeedAction.Error` branches to see when loading ends and side effects are emitted.

### 2026-06-27

- **Explored**: Used graphify plus `FeedStore.kt` to verify how refresh completion is modeled.
- **Learned**: `loadAllFeeds`, `addFeed`, and `deleteFeed` dispatch `FeedAction.Data` on success and `FeedAction.Error` on failure; both branches clear `progress` when the store was loading.
- **Struggled with**: Not yet.
- **Next**: Trace how `FeedSideEffect.Error` crosses from Kotlin `MutableSharedFlow` through `CFlow.watch` into SwiftUI.
- **Explored**: Mapped the project to TCA terminology.
- **Learned**: `FeedStore.dispatch` combines TCA's `Store.send`, reducer switch, state assignment, and effect launching in one class.
- **Next**: Compare this inline reducer with a hypothetical extracted `FeedReducer`.

---

## Quick Reference

### Mastery Levels

| Level | Meaning | Indicator |
|-------|---------|-----------|
| 🔴 Confused | Cannot explain or apply | Need exploration |
| 🟡 Learning | Partial understanding | Making connections |
| 🟢 Confident | Can explain & apply | Ready to teach others |

### Review Schedule (Spaced Repetition)

| Review # | Wait Time | After Success |
|----------|-----------|---------------|
| 1st | 1 day | Schedule 2nd |
| 2nd | 3 days | Schedule 3rd |
| 3rd | 1 week | Schedule 4th |
| 4th | 2 weeks | Schedule 5th |
| 5th+ | Consider 🟢 Confident | Long-term memory |
