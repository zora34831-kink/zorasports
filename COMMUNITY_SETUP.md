# ZORASPORTS Community setup

The community features use Firebase Authentication (Anonymous) and the existing Realtime Database.

## 1. Enable anonymous sign-in
Firebase Console → Authentication → Sign-in method → Anonymous → Enable.

## 2. Merge the following `community` node into the existing Realtime Database rules
Do not replace the complete rules document: preserve the existing rules for announcements, streams, standings, and app releases.

```json
{
  "community": {
    "chat": {
      "messages": {
        ".read": "auth != null",
        "$messageId": {
          ".write": "auth != null && ((!data.exists() && newData.child('uid').val() === auth.uid) || (data.exists() && data.child('uid').val() === auth.uid && !newData.exists()))",
          ".validate": "newData.hasChildren(['uid','name','text','createdAt']) && newData.child('uid').val() === auth.uid && newData.child('name').isString() && newData.child('name').val().length >= 3 && newData.child('name').val().length <= 22 && newData.child('text').isString() && newData.child('text').val().length >= 1 && newData.child('text').val().length <= 240 && newData.child('createdAt').isNumber()"
        }
      },
      "reports": {
        "$messageId": {
          "$reporterUid": {
            ".write": "auth != null && auth.uid === $reporterUid",
            ".validate": "newData.hasChildren(['reason','createdAt']) && newData.child('reason').isString() && newData.child('createdAt').isNumber()"
          }
        }
      }
    },
    "predictions": {
      "$fixtureId": {
        ".read": "auth != null",
        "$uid": {
          ".write": "auth != null && auth.uid === $uid",
          ".validate": "newData.hasChildren(['home','away','updatedAt']) && newData.child('home').isNumber() && newData.child('home').val() >= 0 && newData.child('home').val() <= 30 && newData.child('away').isNumber() && newData.child('away').val() >= 0 && newData.child('away').val() <= 30 && newData.child('updatedAt').isNumber()"
        }
      }
    }
  }
}
```

## Notes
- Chat is a shared public room; names and messages are visible to other signed-in community users.
- Chat is text-only. The app rejects links and a small set of abusive terms, and includes a report action. These client-side checks are not a substitute for active moderation.
- Predictions are one record per anonymous Firebase UID and fixture. A user may change their prediction before kickoff.
