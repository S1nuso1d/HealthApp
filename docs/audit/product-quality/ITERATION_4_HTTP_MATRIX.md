# HTTP QA matrix — disposable SQLite

Pytest exit code: 0. Contract operations: 172; hit: 172;
2xx evidence: 172; 4xx evidence: 169; both: 169; unhit: 0.
ASGI responses recorded: 1306; unmatched (e.g. intentional unknown routes): 3.

This is route-hit evidence, NOT proof of every input, assertion, branch or device flow.
A 5xx can be an asserted degraded provider response; consult module QA reports and pytest output.
No concrete object identifiers, request queries/bodies, or tokens are written.

| Method | OpenAPI path | Observed HTTP codes (counts) |
|---|---|---|
| GET | / | 200 × 2 |
| GET | /achievements/me | 200 × 1, 401 × 2 |
| GET | /action-plan/ | 200 × 1, 401 × 2 |
| POST | /action-plan/generate | 200 × 1, 401 × 1, 422 × 1 |
| DELETE | /action-plan/{action_plan_id} | 200 × 1, 401 × 1, 404 × 1 |
| GET | /action-plan/{action_plan_id} | 200 × 1, 401 × 1, 404 × 2 |
| PATCH | /action-plan/{action_plan_id}/status | 200 × 1, 401 × 1, 404 × 1, 422 × 1 |
| POST | /activity/ | 200 × 4, 401 × 1, 422 × 2 |
| GET | /activity/history | 200 × 4, 401 × 1 |
| GET | /activity/today | 200 × 2, 401 × 1 |
| DELETE | /activity/{activity_id} | 200 × 2, 401 × 1 |
| GET | /activity/{activity_id} | 200 × 4, 401 × 1, 404 × 4 |
| PUT | /activity/{activity_id} | 200 × 2, 401 × 1, 422 × 2 |
| POST | /ai/chat | 200 × 1, 401 × 2, 422 × 1, 429 × 2, 503 × 61 |
| POST | /ai/chat/stream | 200 × 1, 401 × 2, 422 × 1, 503 × 1 |
| GET | /ai/daily-brief | 200 × 1, 401 × 2, 422 × 1, 503 × 1 |
| GET | /ai/dashboard-hints | 200 × 1, 401 × 2, 500 × 1, 503 × 1 |
| POST | /ai/explain-insight | 200 × 1, 401 × 2, 404 × 1, 422 × 1, 503 × 1 |
| GET | /ai/meal_plan | 200 × 1, 401 × 2, 422 × 2, 500 × 1 |
| GET | /ai/proactive-tip | 200 × 1, 401 × 2, 500 × 1, 503 × 1 |
| POST | /ai/recognize-food | 200 × 1, 400 × 2, 401 × 2, 503 × 1 |
| POST | /ai/recognize-text-food | 200 × 1, 401 × 2, 422 × 2, 503 × 1 |
| GET | /ai/recommendations | 200 × 1, 401 × 2, 422 × 1 |
| POST | /ai/sleep-summary | 200 × 1, 401 × 2, 422 × 1 |
| GET | /ai/status | 200 × 2, 401 × 2 |
| GET | /ai/weekly-brief | 200 × 1, 401 × 2, 422 × 1, 503 × 1 |
| GET | /ai/workout_plan | 200 × 1, 401 × 2, 422 × 1, 500 × 1, 503 × 1 |
| GET | /analytics/circadian | 200 × 1, 401 × 1 |
| GET | /analytics/compare | 200 × 1, 401 × 1, 409 × 1 |
| GET | /analytics/experiments | 200 × 3, 401 × 1 |
| POST | /analytics/experiments | 200 × 1, 401 × 1 |
| POST | /analytics/experiments/{experiment_id}/cancel | 200 × 1, 401 × 1 |
| GET | /analytics/influence-factors | 200 × 1, 401 × 1 |
| GET | /analytics/insights | 200 × 1, 401 × 2 |
| GET | /analytics/overview | 200 × 3, 401 × 1 |
| POST | /analytics/rebuild | 200 × 2, 401 × 1 |
| GET | /analytics/recommendations | 200 × 1, 401 × 1 |
| GET | /analytics/runs | 200 × 2, 401 × 2, 422 × 1 |
| GET | /analytics/saved-recommendations | 200 × 2, 401 × 1 |
| PATCH | /analytics/saved-recommendations/{recommendation_id} | 200 × 1, 401 × 1, 422 × 1 |
| GET | /analytics/tonight-risk | 200 × 2, 401 × 1 |
| GET | /analytics/weekly-story | 200 × 1, 401 × 1 |
| POST | /auth/change-password | 200 × 1, 401 × 1 |
| GET | /auth/check-nickname | 200 × 3, 422 × 1 |
| POST | /auth/delete-account | 200 × 2, 400 × 1, 401 × 1 |
| POST | /auth/forgot-password | 200 × 6, 422 × 1 |
| POST | /auth/login | 200 × 3, 401 × 52, 422 × 1, 429 × 4 |
| POST | /auth/logout | 200 × 1, 401 × 1 |
| POST | /auth/refresh | 200 × 3, 401 × 5 |
| POST | /auth/register/complete | 200 × 137, 400 × 1, 422 × 1 |
| POST | /auth/register/start | 200 × 138, 422 × 1 |
| POST | /auth/reset-password | 200 × 2, 400 × 10 |
| GET | /cycle/ | 200 × 5, 401 × 2 |
| POST | /cycle/ | 200 × 3, 401 × 1, 422 × 2 |
| GET | /cycle/insights | 200 × 2, 401 × 1, 403 × 1, 422 × 1 |
| DELETE | /cycle/{entry_id} | 204 × 1, 401 × 1, 404 × 1 |
| PUT | /cycle/{entry_id} | 200 × 1, 401 × 1, 404 × 1, 422 × 2 |
| GET | /dashboard/goals-calendar | 200 × 13, 401 × 1 |
| GET | /dashboard/home | 200 × 1, 401 × 2, 422 × 1 |
| GET | /day-tags | 200 × 3, 401 × 1, 422 × 1 |
| DELETE | /day-tags/{day} | 200 × 2, 401 × 1 |
| PUT | /day-tags/{day} | 200 × 4, 401 × 1, 422 × 2 |
| GET | /export/csv | 200 × 2, 401 × 2, 422 × 1 |
| GET | /export/report | 200 × 2, 401 × 2, 422 × 1 |
| GET | /health/samples | 200 × 2, 401 × 1 |
| GET | /healthz | 200 × 1 |
| POST | /hydration/ | 200 × 57, 401 × 1 |
| GET | /hydration/history | 200 × 6, 401 × 2, 422 × 1 |
| GET | /hydration/today | 200 × 1, 401 × 2 |
| DELETE | /hydration/{record_id} | 200 × 1, 401 × 1, 404 × 1 |
| GET | /hydration/{record_id} | 200 × 1, 401 × 1, 404 × 3 |
| PUT | /hydration/{record_id} | 200 × 1, 400 × 1, 401 × 1, 404 × 1, 422 × 1 |
| POST | /import/batch | 200 × 1, 400 × 1, 401 × 1, 409 × 1 |
| POST | /import/csv | 200 × 2, 401 × 1 |
| POST | /import/health-connect/v1 | 200 × 38, 401 × 1, 403 × 1 |
| GET | /integrations/fatsecret/food | 200 × 1, 400 × 1, 401 × 2, 422 × 1, 502 × 1, 503 × 1 |
| GET | /integrations/fatsecret/foods/barcode | 200 × 1, 400 × 1, 401 × 2, 422 × 1, 502 × 1, 503 × 1 |
| GET | /integrations/fatsecret/foods/search | 200 × 1, 400 × 1, 401 × 2, 422 × 1, 502 × 1, 503 × 1 |
| DELETE | /integrations/fatsecret/link | 200 × 1, 401 × 2 |
| POST | /integrations/fatsecret/link | 200 × 3, 401 × 2, 422 × 4 |
| POST | /meal/ | 200 × 16, 401 × 1, 500 × 1 |
| POST | /meal/copy-day | 200 × 2, 401 × 2, 422 × 1 |
| GET | /meal/foods/barcode/{code} | 200 × 2, 401 × 1, 404 × 1 |
| POST | /meal/foods/catalog | 200 × 12, 401 × 1 |
| GET | /meal/foods/catalog/{item_id} | 200 × 6, 401 × 1 |
| PUT | /meal/foods/catalog/{item_id} | 200 × 4, 401 × 1 |
| GET | /meal/foods/catalog/{item_id}/image | 200 × 2, 401 × 2, 404 × 1 |
| POST | /meal/foods/catalog/{item_id}/image | 200 × 2, 401 × 1, 403 × 1 |
| GET | /meal/foods/mine | 200 × 2, 401 × 2 |
| GET | /meal/foods/search | 200 × 13, 401 × 1 |
| GET | /meal/history | 200 × 8, 401 × 3 |
| POST | /meal/label/ocr | 200 × 1, 400 × 1, 401 × 2, 422 × 1, 503 × 1 |
| POST | /meal/label/parse | 200 × 1, 401 × 2, 422 × 2 |
| GET | /meal/saved | 200 × 2, 401 × 1 |
| POST | /meal/saved | 200 × 1, 401 × 1, 422 × 4 |
| DELETE | /meal/saved/{saved_id} | 200 × 1, 401 × 1, 404 × 1 |
| PUT | /meal/saved/{saved_id} | 200 × 1, 401 × 1, 404 × 1, 422 × 4 |
| GET | /meal/today | 200 × 2, 401 × 2 |
| DELETE | /meal/{meal_id} | 200 × 3, 401 × 1, 404 × 2 |
| GET | /meal/{meal_id} | 200 × 2, 401 × 1, 404 × 3 |
| PUT | /meal/{meal_id} | 200 × 3, 401 × 1, 404 × 2, 422 × 4 |
| GET | /meta/app-config | 200 × 1 |
| GET | /pills/ | 200 × 4, 401 × 2 |
| POST | /pills/ | 201 × 2, 401 × 1, 422 × 1 |
| DELETE | /pills/{reminder_id} | 204 × 1, 401 × 1, 404 × 1 |
| PUT | /pills/{reminder_id} | 200 × 1, 401 × 1, 404 × 1, 422 × 1 |
| GET | /profile/me | 200 × 6, 401 × 10, 426 × 1 |
| PUT | /profile/me | 200 × 5, 401 × 1, 422 × 1 |
| DELETE | /profile/me/avatar | 200 × 1, 401 × 1 |
| GET | /profile/me/avatar | 200 × 1, 401 × 1, 404 × 3 |
| POST | /profile/me/avatar | 200 × 2, 400 × 2, 401 × 1 |
| POST | /sleep/ | 200 × 18, 401 × 1, 409 × 5 |
| GET | /sleep/history | 200 × 1, 401 × 2 |
| GET | /sleep/today | 200 × 1, 401 × 2 |
| DELETE | /sleep/{sleep_id} | 200 × 2, 401 × 1 |
| GET | /sleep/{sleep_id} | 200 × 1, 401 × 1, 404 × 1 |
| PUT | /sleep/{sleep_id} | 200 × 2, 401 × 1, 409 × 1 |
| POST | /smart/generate | 200 × 1, 401 × 2, 422 × 1 |
| GET | /smart/reminders/active | 200 × 6, 401 × 2 |
| PATCH | /smart/reminders/{reminder_id}/complete | 200 × 1, 401 × 1, 404 × 1 |
| PATCH | /smart/reminders/{reminder_id}/dismiss | 200 × 1, 401 × 1, 404 × 1 |
| PATCH | /smart/reminders/{reminder_id}/read | 200 × 2, 401 × 1 |
| GET | /smart/triggers/active | 200 × 1, 401 × 2 |
| GET | /social/activities/linkable | 200 × 1, 401 × 2 |
| GET | /social/challenges | 200 × 2, 401 × 2 |
| POST | /social/challenges | 200 × 1, 401 × 1, 422 × 1 |
| GET | /social/challenges/weekly | 200 × 2, 401 × 2 |
| POST | /social/challenges/{challenge_id}/join | 200 × 2, 401 × 1 |
| GET | /social/challenges/{challenge_id}/leaderboard | 200 × 1, 401 × 1 |
| POST | /social/challenges/{challenge_id}/leave | 200 × 1, 401 × 1, 404 × 2 |
| GET | /social/clubs | 200 × 1, 401 × 2 |
| POST | /social/clubs | 200 × 4, 401 × 1 |
| GET | /social/clubs/notifications/recent | 200 × 4, 401 × 2 |
| POST | /social/clubs/notifications/{notification_id}/read | 200 × 2, 401 × 1 |
| GET | /social/clubs/{club_id} | 200 × 4, 401 × 1, 404 × 1 |
| PUT | /social/clubs/{club_id} | 200 × 1, 401 × 1, 403 × 1 |
| POST | /social/clubs/{club_id}/join | 200 × 4, 401 × 1 |
| POST | /social/clubs/{club_id}/leave | 200 × 2, 401 × 1 |
| GET | /social/clubs/{club_id}/members | 200 × 2, 401 × 1 |
| DELETE | /social/clubs/{club_id}/members/{member_user_id} | 200 × 1, 401 × 1, 403 × 1 |
| PATCH | /social/clubs/{club_id}/members/{member_user_id} | 200 × 1, 401 × 1 |
| GET | /social/clubs/{club_id}/posts | 200 × 2, 401 × 1 |
| POST | /social/clubs/{club_id}/posts | 200 × 1, 400 × 1, 401 × 1, 403 × 1 |
| POST | /social/clubs/{club_id}/posts/{post_id}/vote | 200 × 2, 400 × 1, 401 × 1 |
| GET | /social/feed | 200 × 1, 401 × 2 |
| POST | /social/feed | 200 × 6, 400 × 2, 401 × 1 |
| POST | /social/feed/media | 200 × 1, 401 × 1 |
| GET | /social/feed/media/{filename} | 200 × 1, 400 × 1, 401 × 2 |
| DELETE | /social/feed/{post_id} | 200 × 2, 401 × 1, 403 × 2 |
| GET | /social/feed/{post_id}/comments | 200 × 2, 401 × 1, 403 × 1, 404 × 1 |
| POST | /social/feed/{post_id}/comments | 200 × 3, 401 × 1, 403 × 1, 422 × 1 |
| POST | /social/feed/{post_id}/reactions | 200 × 5, 400 × 1, 401 × 1, 403 × 1 |
| GET | /social/friends | 200 × 1, 401 × 1 |
| GET | /social/friends/pending | 200 × 3, 401 × 1 |
| POST | /social/friends/request | 200 × 6, 400 × 1, 401 × 1, 403 × 1 |
| POST | /social/friends/{friendship_id}/accept | 200 × 3, 401 × 1, 404 × 1 |
| POST | /social/friends/{friendship_id}/decline | 200 × 1, 401 × 1, 404 × 1 |
| DELETE | /social/friends/{user_id} | 200 × 1, 401 × 1 |
| GET | /social/privacy | 200 × 1, 401 × 2 |
| PUT | /social/privacy | 200 × 4, 401 × 1, 422 × 1 |
| GET | /social/stories | 200 × 2, 401 × 1 |
| POST | /social/stories | 200 × 1, 401 × 1 |
| POST | /social/stories/{story_id}/view | 200 × 3, 401 × 1 |
| GET | /social/users/search | 200 × 6, 401 × 1 |
| GET | /social/users/{user_id}/avatar | 200 × 1, 401 × 2, 403 × 1, 404 × 1 |
| DELETE | /social/users/{user_id}/block | 200 × 1, 401 × 1 |
| POST | /social/users/{user_id}/block | 200 × 1, 401 × 1 |
| GET | /social/users/{user_id}/profile | 200 × 1, 401 × 1, 403 × 1 |
| GET | /states/ | 200 × 1, 401 × 1 |
| POST | /states/ | 200 × 2, 401 × 1 |
| DELETE | /states/{state_id} | 200 × 1, 401 × 2, 404 × 2 |
| GET | /states/{state_id} | 200 × 1, 401 × 2, 404 × 2 |
