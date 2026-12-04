# Focus — Data Models, Room Schemas & Bundled Assets Map

**Source of Truth:** `regain-smali/smali/C0/e.smali` (Room `Database_Impl` DDL) and `.secrets/seed/export/` + `regain-decompiled/resources/`.

---

## 1. Bundled Assets & Seed Datasets Copied into `Focus/`

All data below is local, PII-free, and bundled directly into `Focus/app/src/main/`:

| File in `Focus/` | Source | Volume | Purpose & Fields |
|---|---|---|---|
| `assets/AICoach.db` | `regain-decompiled/resources/assets/AICoach.db` | 732 rows | Pre-packaged SQLite DB (`AICoachResponseData`: `gpt_model`, `app_id`, `app_type`, `usage_minutes_bucket`, `time_of_day_bucket`, `ai_response`, `ai_response_length`, `ai_response_category`, `approved`, `shown_count`, `liked_count`, `disliked_count`, `user_shown_count`, `user_liked_count`, `user_disliked_count`, `action_json`, `created_at`, `modified_at`) |
| `assets/onboarding/exam_story_stats.json` | `regain-decompiled/resources/assets/onboarding/exam_story_stats.json` | 1 doc | `hoursByScreen`, `chanceMaxPct`, `noStatsExams`, `exams`, `notShown` (basis-point chance rules) |
| `assets/seed/seed_summary.json` | `.secrets/seed/export/seed_summary.json` | metadata | Seed build timestamp & row counts |
| `assets/seed/apps.json` | `.secrets/seed/export/apps.json` | 1,039 apps | `app_id`, `playstore_category`, `regain_category` (`distracting`/`productive`/`others`), `source` |
| `assets/seed/websites.json` | `.secrets/seed/export/websites.json` | 140 domains | `domain`, `category` (`productive`/`distracting`/`unknown`), `favicon_url` |
| `assets/seed/youtube_channels.json` | `.secrets/seed/export/youtube_channels.json` | 67 channels | `channel_id`, `title`, `handle`, `subscriber_count`, `is_productive` |
| `assets/seed/productive_channels.json` | `.secrets/seed/export/productive_channels.json` | 9,995 names | `channel_name`, `is_productive` |
| `assets/seed/exams.json` | `.secrets/seed/export/exams.json` | 816 exams | `id`, `name`, `category`, `aliases[]`, `popularity`, `full_name` |
| `assets/seed/coach.json` | `.secrets/seed/export/coach.json` | 732 rows | JSON export of `AICoach.db` |
| `assets/seed/themes.json` | `.secrets/seed/export/themes.json` | 18 themes | `id`, `name`, `category`, `plus_only`, `free_for_old_users`, `image_url`, `video_url` |
| `assets/seed/music.json` | `.secrets/seed/export/music.json` | 10 tracks | `key`, `name`, `url`, `requires_plus` |
| `res/raw/app_category_offline.json` | `regain-decompiled/resources/res/raw/app_category_offline.json` | 1,000 apps | `{"data": [{app_id, playstore_category, regain_category, avg_usage}]}` |
| `res/raw/notification_channel_meta.json` | `regain-decompiled/resources/res/raw/notification_channel_meta.json` | 4,969 records | `{"response_data": [{id, app_id, channel_id, channel_name, tag, show_in_setup, whitelist, importance, bypass_dnd, deleted, group_id}]}` |
| `res/raw/suggested_channel_meta.json` | `regain-decompiled/resources/res/raw/suggested_channel_meta.json` | JSON list | `{"data": [{channelId, title, subscriberCount, thumbnailUrl}]}` |
| `res/raw/suggested_websites_meta.json` | `regain-decompiled/resources/res/raw/suggested_websites_meta.json` | JSON list | `{"suggested_websites": [{domain, name, category, thumbnail_url}]}` |
| `res/raw/avg_usage_data_before_our_app.json` | `regain-decompiled/resources/res/raw/avg_usage_data_before_our_app.json` | JSON map | Sample pre-Regain app daily-average usage map (fallback for empty `before_regain_usage`) |

*(Note: All `.secrets/` credentials/raw probes are excluded; only the sanitized `export/` JSONs are copied.)*

---

## 2. Regain Room Tables to Port (Grouped by Milestone)

### Excluded Regain Databases / Tables (Out of Scope)
- **Social Focus Groups:** `group_meta`, `group_category`, `user_joined_groups`, `group_reaction`, `group_nudge`, `groups_pinned`, `pending_invites`, `suggested_groups`, `group_member_preferences`, `focus_session_rank_snapshot`.
- **Invites & Referrals:** `InviteLink`, `InviteSuccessfulMapping`, `GroupInviteCount`, `GroupInviteRewards`.
- **Telemetry / Cache / Legacy:** `AnalyticsDatabase` (`analytics_events`, `user_properties`), `NetworkLogsDatabase`, `ResponseCacheDatabase` (`cached_response`), `AppUsageStatsDatabase` (`AppUsageStats` — empty/legacy), `focus_timer_blocked_apps` (dropped), `focus_timer_session_distracting_app_usage` (unused).

### M0 — Scaffold (`FocusDatabase` v1)
```sql
CREATE TABLE IF NOT EXISTS `seed_meta` (
    `dataset_key` TEXT NOT NULL PRIMARY KEY,
    `version` TEXT NOT NULL,
    `row_count` INTEGER NOT NULL,
    `imported_at` INTEGER NOT NULL
)
```

### M1 — Usage Stats, Phone Unlocks & App Categories
```sql
CREATE TABLE IF NOT EXISTS `AppUsage` (
    `app_id` TEXT NOT NULL, `usage_date` TEXT NOT NULL, `usage_timestamp` INTEGER NOT NULL,
    `usage_in_millis` INTEGER NOT NULL, `pm_usage_in_millis` INTEGER NOT NULL, `created_at` INTEGER NOT NULL,
    PRIMARY KEY(`app_id`, `usage_timestamp`)
)

CREATE TABLE IF NOT EXISTS `EventData` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `app_id` TEXT NOT NULL, `class_name` TEXT NOT NULL,
    `event_type` INTEGER NOT NULL, `usage_timestamp` INTEGER NOT NULL, `usage_date` TEXT NOT NULL
)
-- UNIQUE INDEX ON EventData(app_id, class_name, event_type, usage_timestamp)

CREATE TABLE IF NOT EXISTS `app_usage_today` (
    `app_id` TEXT NOT NULL, `usage_in_millis` INTEGER NOT NULL,
    `pm_usage_in_millis` INTEGER NOT NULL, `last_updated_at` INTEGER NOT NULL,
    PRIMARY KEY(`app_id`)
)

CREATE TABLE IF NOT EXISTS `installed_apps_meta` (
    `app_id` TEXT NOT NULL, `app_name` TEXT NOT NULL, `android_category` TEXT,
    `pre_regain_usage_in_mins` INTEGER, `num_days_considered_for_usage` INTEGER,
    `installed_at` INTEGER NOT NULL, `uninstalled_at` INTEGER,
    `is_installed` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL,
    PRIMARY KEY(`app_id`)
)

CREATE TABLE IF NOT EXISTS `UserAppCategory` (`app_id` TEXT NOT NULL PRIMARY KEY, `user_category` TEXT NOT NULL)
CREATE TABLE IF NOT EXISTS `RegainAppCategory` (`app_id` TEXT NOT NULL PRIMARY KEY, `playstore_category` TEXT, `regain_category` TEXT NOT NULL)
CREATE TABLE IF NOT EXISTS `distracting_apps` (`app_id` TEXT NOT NULL PRIMARY KEY, `created_at` INTEGER NOT NULL)

CREATE TABLE IF NOT EXISTS `before_regain_usage` (
    `app_id` TEXT NOT NULL PRIMARY KEY, `pre_regain_usage_in_mins` INTEGER,
    `num_days_considered_for_usage` INTEGER, `created_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `user_total_usage` (
    `total_usage_date` TEXT NOT NULL PRIMARY KEY, `phone_total_usage_in_mins` INTEGER NOT NULL,
    `phone_total_distracting_usage_in_mins` INTEGER NOT NULL, `created_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `phone_lock_unlock_event` (
    `event_timestamp` INTEGER NOT NULL PRIMARY KEY, `event_type` TEXT NOT NULL, `event_date` TEXT NOT NULL
)

CREATE TABLE IF NOT EXISTS `app_heartbeat` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL,
    `timestamp` INTEGER NOT NULL, `trusted_timestamp` INTEGER, `created_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `feature_status` (
    `feature_id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `is_seen` INTEGER NOT NULL,
    `is_tried` INTEGER NOT NULL, `pause_expiry_time` INTEGER, `is_enabled` INTEGER NOT NULL,
    `is_on_boarding_done` INTEGER, `is_setup_done` INTEGER, `difficulty_level` TEXT NOT NULL,
    `reward_coins` INTEGER NOT NULL, `is_reward_collected` INTEGER NOT NULL, `strict_mode_expiry_time` INTEGER
)
```

### M2 — App Limits & Proxy Launcher
```sql
CREATE TABLE IF NOT EXISTS `app_limit` (
    `app_id` TEXT NOT NULL PRIMARY KEY, `app_limit_mins` INTEGER NOT NULL, `enabled` INTEGER NOT NULL,
    `pause_expiry_time` INTEGER, `difficulty` TEXT NOT NULL, `streak_start_timestamp` INTEGER NOT NULL,
    `snooze_start_time` INTEGER, `snooze_selected_time_ms` INTEGER, `snooze_expiry_time` INTEGER,
    `add_lr_suggestion_expiry_time` INTEGER, `nudge_expiry_time` INTEGER NOT NULL,
    `ignore_limit_expiry_time` INTEGER, `streak_success_shown_time` INTEGER,
    `one_more_min_start_time` INTEGER, `created_at` INTEGER NOT NULL,
    `is_ob_overlay_shown` INTEGER NOT NULL, `eu_total` INTEGER NOT NULL, `eu_today` INTEGER NOT NULL,
    `eu_today_reset_expiry` INTEGER NOT NULL, `goal_start_time` INTEGER, `goal_days` INTEGER,
    `is_strict_mode_enabled` INTEGER NOT NULL, `strict_mode_expiry_time` INTEGER
)

CREATE TABLE IF NOT EXISTS `user_selected_launcher` (
    `id` INTEGER NOT NULL PRIMARY KEY, `package_name` TEXT NOT NULL, `activity_class_name` TEXT NOT NULL
)
```

### M3 — Website Blocking & Productive Mode
```sql
CREATE TABLE IF NOT EXISTS `blocked_domain_details` (
    `domain_name` TEXT NOT NULL PRIMARY KEY, `category` TEXT, `thumbnail_url` TEXT NOT NULL,
    `is_blocked` INTEGER NOT NULL, `created_at` INTEGER NOT NULL
)
CREATE TABLE IF NOT EXISTS `blocked_website_config` (
    `type` TEXT NOT NULL PRIMARY KEY, `is_enabled` INTEGER NOT NULL, `created_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `productive_mode_events` (
    `app_id` TEXT NOT NULL, `event_type` INTEGER NOT NULL, `usage_timestamp` INTEGER NOT NULL,
    `usage_date` TEXT NOT NULL, PRIMARY KEY(`app_id`, `event_type`, `usage_timestamp`)
)
CREATE TABLE IF NOT EXISTS `productive_mode_app_usage` (
    `app_id` TEXT NOT NULL, `usage_date` TEXT NOT NULL, `usage_timestamp` INTEGER NOT NULL,
    `usage_in_millis` INTEGER NOT NULL, PRIMARY KEY(`app_id`, `usage_timestamp`)
)
CREATE TABLE IF NOT EXISTS `productive_mode_tags` (
    `app_id` TEXT NOT NULL, `key_word` TEXT NOT NULL, `tag` TEXT NOT NULL,
    `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`app_id`, `key_word`)
)
CREATE TABLE IF NOT EXISTS `productive_mode_channel_meta_data` (
    `channel_id` TEXT NOT NULL, `key_word` TEXT NOT NULL PRIMARY KEY, `channel_handle` TEXT NOT NULL,
    `subscriber_count` INTEGER NOT NULL, `thumbnail_url` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `is_productive` INTEGER
)
CREATE TABLE IF NOT EXISTS `productive_mode_allowed_key_words` (`key_word` TEXT NOT NULL PRIMARY KEY, `created_at` INTEGER NOT NULL)
CREATE TABLE IF NOT EXISTS `pm_whitelisted_keywords` (`key_word` TEXT NOT NULL PRIMARY KEY, `created_at` INTEGER NOT NULL)
CREATE TABLE IF NOT EXISTS `pm_channel_event_data` (
    `app_id` TEXT NOT NULL, `event_name` TEXT NOT NULL, `event_type` INTEGER NOT NULL,
    `channel_name` TEXT, `channel_handle` TEXT, `usage_timestamp` INTEGER NOT NULL,
    `usage_date` TEXT NOT NULL, PRIMARY KEY(`app_id`, `event_name`, `usage_timestamp`)
)
CREATE TABLE IF NOT EXISTS `website_meta_data` (
    `domain_name` TEXT NOT NULL PRIMARY KEY, `category` TEXT, `thumbnail_url` TEXT NOT NULL, `created_at` INTEGER NOT NULL
)
CREATE TABLE IF NOT EXISTS `pm_allowed_websites` (`domain_name` TEXT NOT NULL PRIMARY KEY, `created_at` INTEGER NOT NULL)
```

### M4 — Focus Timer, Pomodoro, Focus Schedules & Focus Music
```sql
CREATE TABLE IF NOT EXISTS `ft_user_tag` (
    `tag_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tag_name` TEXT NOT NULL,
    `tag_colour_hex` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `focus_timer_session` (
    `session_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `duration_in_millis` INTEGER,
    `start_time` INTEGER NOT NULL, `is_locked_in` INTEGER NOT NULL,
    `break_duration_in_millis` INTEGER NOT NULL, `breaks_allowed_count` INTEGER NOT NULL,
    `breaks_taken_count` INTEGER NOT NULL, `break_expiry_time` INTEGER, `zen_mode_config_id` INTEGER,
    `disable_end_button_shown` INTEGER NOT NULL, `tag_id` INTEGER,
    `is_launcher_blocked` INTEGER NOT NULL, `c68_block_notifications` INTEGER NOT NULL DEFAULT 0,
    `is_uninstall_blocked` INTEGER NOT NULL, `block_notifications` INTEGER NOT NULL,
    `name` TEXT, `emoji` TEXT, `description` TEXT, `updated_at` INTEGER,
    `mode` TEXT NOT NULL, `long_break_duration_in_millis` INTEGER NOT NULL,
    `rounds_per_cycle` INTEGER NOT NULL, `session_status` TEXT NOT NULL,
    FOREIGN KEY(`tag_id`) REFERENCES `ft_user_tag`(`tag_id`) ON UPDATE NO ACTION ON DELETE SET NULL
)

CREATE TABLE IF NOT EXISTS `focus_timer_events` (
    `session_id` INTEGER NOT NULL, `event_type` INTEGER NOT NULL, `event_timestamp` INTEGER NOT NULL,
    `trusted_timestamp` INTEGER, PRIMARY KEY(`session_id`, `event_type`, `event_timestamp`),
    FOREIGN KEY(`session_id`) REFERENCES `focus_timer_session`(`session_id`)
)

CREATE TABLE IF NOT EXISTS `focus_timer_config` (
    `id` INTEGER NOT NULL PRIMARY KEY, `last_timer_duration_in_millis` INTEGER NOT NULL,
    `last_selected_music` TEXT NOT NULL, `last_selected_mode` TEXT NOT NULL, `default_tag_id` INTEGER,
    `last_timer_break_duration_in_millis` INTEGER NOT NULL, `last_timer_breaks_allowed_count` INTEGER NOT NULL,
    `last_stopwatch_break_duration_in_millis` INTEGER NOT NULL, `last_stopwatch_breaks_allowed_count` INTEGER NOT NULL,
    `is_locked_in` INTEGER NOT NULL, `is_launcher_blocked` INTEGER NOT NULL,
    `c68_block_notifications` INTEGER NOT NULL DEFAULT 0, `is_uninstall_blocked` INTEGER NOT NULL,
    `block_notifications` INTEGER NOT NULL, `last_pomodoro_focus_duration_in_millis` INTEGER NOT NULL,
    `last_pomodoro_short_break_duration_in_millis` INTEGER NOT NULL,
    `last_pomodoro_long_break_duration_in_millis` INTEGER NOT NULL, `last_pomodoro_rounds_per_cycle` INTEGER NOT NULL,
    FOREIGN KEY(`default_tag_id`) REFERENCES `ft_user_tag`(`tag_id`) ON DELETE SET NULL
)

CREATE TABLE IF NOT EXISTS `focus_timer_allowed_apps` (
    `app_id` TEXT NOT NULL, `access_control` TEXT NOT NULL, `zen_mode_config_id` INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(`app_id`, `zen_mode_config_id`)
)

CREATE TABLE IF NOT EXISTS `focus_timer_app_restrictions` (
    `app_id` TEXT NOT NULL, `zen_mode_config_id` INTEGER NOT NULL, `restriction_type` TEXT NOT NULL,
    `is_enabled` INTEGER NOT NULL, PRIMARY KEY(`app_id`, `zen_mode_config_id`, `restriction_type`),
    FOREIGN KEY(`app_id`, `zen_mode_config_id`) REFERENCES `focus_timer_allowed_apps`(`app_id`, `zen_mode_config_id`) ON DELETE CASCADE
)

CREATE TABLE IF NOT EXISTS `focus_timer_session_stats` (
    `session_id` INTEGER NOT NULL, `focus_date` TEXT NOT NULL, `focus_time_in_millis` INTEGER NOT NULL,
    `start_time` INTEGER NOT NULL, `end_time` INTEGER NOT NULL,
    `distracting_usage_in_millis` INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(`session_id`, `focus_date`),
    FOREIGN KEY(`session_id`) REFERENCES `focus_timer_session`(`session_id`)
)

CREATE TABLE IF NOT EXISTS `focus_timer_session_app_usage` (
    `session_id` INTEGER NOT NULL, `focus_date` TEXT NOT NULL, `app_id` TEXT NOT NULL,
    `usage_in_millis` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL,
    PRIMARY KEY(`session_id`, `focus_date`, `app_id`),
    FOREIGN KEY(`session_id`) REFERENCES `focus_timer_session`(`session_id`)
)

CREATE TABLE IF NOT EXISTS `music_file_last_played` (`file_name` TEXT NOT NULL PRIMARY KEY, `last_played_timestamp` INTEGER NOT NULL)

CREATE TABLE IF NOT EXISTS `focus_schedule_config` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `color_hex_value` TEXT NOT NULL,
    `emoji_string` TEXT NOT NULL, `start_time_in_mins` INTEGER NOT NULL, `duration_in_mins` INTEGER NOT NULL,
    `days` TEXT NOT NULL, `bad_app_ids` TEXT NOT NULL, `streak_points` INTEGER NOT NULL,
    `streak_updated_timestamp` INTEGER NOT NULL, `template_id` TEXT NOT NULL,
    `break_duration_in_millis` INTEGER NOT NULL, `breaks_allowed_count` INTEGER NOT NULL,
    `block_notifications` INTEGER NOT NULL, `pause_expiry_time` INTEGER, `tag_id` INTEGER,
    `schedule_type` TEXT NOT NULL, `parent_config_id` INTEGER, `config_status` TEXT NOT NULL,
    `start_date` INTEGER, `end_date` INTEGER, `description` TEXT,
    `c68_alarm_enabled` INTEGER NOT NULL DEFAULT 0, `c68_alarm_background` INTEGER NOT NULL DEFAULT 0,
    `c68_strict_mode` INTEGER NOT NULL DEFAULT 0, `c68_block_launcher` INTEGER NOT NULL DEFAULT 0,
    `c68_uninstall_protection` INTEGER NOT NULL DEFAULT 0, `c68_block_notifications` INTEGER NOT NULL DEFAULT 0,
    `created_at` INTEGER, `modified_at` INTEGER NOT NULL,
    FOREIGN KEY(`tag_id`) REFERENCES `ft_user_tag`(`tag_id`) ON DELETE SET NULL
)

CREATE TABLE IF NOT EXISTS `focus_schedule_day_wise` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `zen_mode_id` INTEGER NOT NULL,
    `date_timestamp` INTEGER NOT NULL, `start_timestamp` INTEGER NOT NULL, `end_timestamp` INTEGER NOT NULL,
    `is_session_end` INTEGER NOT NULL, `breaks_allowed_count` INTEGER NOT NULL,
    `breaks_taken_count` INTEGER NOT NULL, `break_end_time` INTEGER NOT NULL, `is_snoozed` INTEGER NOT NULL,
    `max_wait_time_for_end_session_in_secs` INTEGER NOT NULL, `max_wait_time_for_break_in_secs` INTEGER NOT NULL,
    `is_session_started_by_user` INTEGER NOT NULL, `is_nudge_shown_during_unlock` INTEGER NOT NULL,
    FOREIGN KEY(`zen_mode_id`) REFERENCES `focus_schedule_config`(`id`)
)

CREATE TABLE IF NOT EXISTS `focus_schedule_delete_entries` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `zen_mode_id` INTEGER NOT NULL,
    `date_timestamp` INTEGER NOT NULL, `created_at` INTEGER NOT NULL,
    FOREIGN KEY(`zen_mode_id`) REFERENCES `focus_schedule_config`(`id`)
)
```

### M5 — Study Goals, Study Stamps & AI Coach
```sql
CREATE TABLE IF NOT EXISTS `daily_study_goal` (
    `epoch_day` INTEGER NOT NULL PRIMARY KEY, `goal_minutes` INTEGER NOT NULL,
    `is_active_day` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `study_stamp` (
    `id` TEXT NOT NULL PRIMARY KEY, `epoch_day` INTEGER NOT NULL, `session_id` INTEGER,
    `session_start_ms` INTEGER, `created_at` INTEGER NOT NULL, `caption` TEXT NOT NULL,
    `filter` TEXT NOT NULL, `shape` TEXT NOT NULL, `file_name` TEXT NOT NULL,
    `upload_status` TEXT NOT NULL, `remote_key` TEXT, `deleted_at` INTEGER, `updated_at` INTEGER NOT NULL
)

-- Pre-packaged SQLite asset: assets/AICoach.db
CREATE TABLE `AICoachResponseData` (
    `gpt_model` TEXT NOT NULL, `app_id` TEXT NOT NULL, `app_type` TEXT NOT NULL,
    `usage_minutes_bucket` TEXT NOT NULL, `time_of_day_bucket` TEXT NOT NULL,
    `ai_response` TEXT NOT NULL, `ai_response_length` INTEGER NOT NULL,
    `ai_response_category` TEXT NOT NULL, `approved` INTEGER NOT NULL,
    `shown_count` INTEGER NOT NULL, `liked_count` INTEGER NOT NULL, `disliked_count` INTEGER NOT NULL,
    `user_shown_count` INTEGER NOT NULL, `user_liked_count` INTEGER NOT NULL, `user_disliked_count` INTEGER NOT NULL,
    `action_json` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL,
    PRIMARY KEY(`gpt_model`, `app_id`, `app_type`, `usage_minutes_bucket`, `time_of_day_bucket`, `ai_response`)
)
```

### M6 — Notification Batching
```sql
CREATE TABLE IF NOT EXISTS `notification_meta_data` (
    `key` TEXT NOT NULL PRIMARY KEY, `id` INTEGER, `ranking` INTEGER, `title` TEXT, `text` TEXT,
    `expanded_text` TEXT, `category` TEXT, `large_icon` TEXT, `large_icon_path` TEXT,
    `package_name` TEXT NOT NULL, `post_time` INTEGER NOT NULL, `channel_id` TEXT, `tag` TEXT,
    `uid` INTEGER, `user` TEXT, `group_id` TEXT, `group_key` TEXT, `sub_text` TEXT, `big_text` TEXT,
    `info_text` TEXT, `group_summary_text` TEXT, `summary_text` TEXT, `is_clearable` INTEGER,
    `is_dismissed` INTEGER NOT NULL, `is_group_conversation` INTEGER,
    `created_at` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `notification_user_tag_data` (
    `package_name` TEXT NOT NULL, `channel_id` TEXT NOT NULL, `notification_key` TEXT NOT NULL,
    `tag` TEXT NOT NULL, `user_edited` INTEGER NOT NULL, `source` TEXT,
    `created_at` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL,
    PRIMARY KEY(`package_name`, `channel_id`, `notification_key`)
)

CREATE TABLE IF NOT EXISTS `notification_channel_meta_data` (
    `id` INTEGER NOT NULL PRIMARY KEY, `app_id` TEXT NOT NULL, `channel_id` TEXT NOT NULL,
    `channel_name` TEXT NOT NULL, `tag` TEXT NOT NULL, `show_in_setup` INTEGER NOT NULL,
    `whitelist` INTEGER NOT NULL, `importance` INTEGER NOT NULL, `bypass_dnd` INTEGER NOT NULL,
    `deleted` INTEGER NOT NULL, `group_id` TEXT, `created_at` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL
)

CREATE TABLE IF NOT EXISTS `notification_history_data` (
    `app_id` TEXT NOT NULL, `channel_id` TEXT NOT NULL, `key` TEXT NOT NULL,
    `title` TEXT NOT NULL, `post_time` INTEGER NOT NULL,
    PRIMARY KEY(`app_id`, `channel_id`, `key`, `post_time`)
)

CREATE TABLE IF NOT EXISTS `notification_current_tag_data` (
    `package_name` TEXT NOT NULL, `channel_id` TEXT NOT NULL, `notification_key` TEXT NOT NULL,
    `tag` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `modified_at` INTEGER NOT NULL,
    PRIMARY KEY(`package_name`, `channel_id`, `notification_key`)
)
```
