# NPC Dialogue Test

Build with Java 25 from the Cloudburst root:

```powershell
.\gradlew.bat -p examples/npc-dialogue-test build
```

Install `build/libs/npc-dialogue-test.jar` in `server/run/plugins`, then restart the server.
The plugin compiles against the API in this checkout and does not bundle it.
Commands require `cloudburst.command.gamemode`.

Run `/gamemode s`, then `/nt spawn`. Wait until the NPC appears before running `/nt open`.
You can also interact with the NPC. Native editing is a separate, explicitly enabled path.

| Command | Expected Result |
| --- | --- |
| `/nt open` | Next scene and Back change scenes for you alone. Finish reports SELECTED. Closing without a button reports USER_CLOSED. |
| `/nt six` | Six buttons report distinct IDs from button_1 to button_6. |
| `/nt empty` | No action buttons. Closing reports USER_CLOSED. |
| `/nt shared` | Nearby players tracking the NPC receive independent sessions for the same scene. One viewer's selection or close leaves the others unchanged. |
| `/nt replace` | Leave the first scene open. After two seconds it reports REPLACED and the second scene appears. |
| `/nt autoclose` | Leave the scene open. It closes after two seconds with SERVER_CLOSED. |
| `/nt despawn` | Leave the scene open. The NPC is removed after two seconds and the request ends with ENTITY_REMOVED. |
| `/nt cancel` | The opening event is cancelled. No dialogue appears and the result is CANCELLED. |
| `/nt busy` | A regular form opens. The NPC request reports USER_BUSY without replacing it. |
| `/nt close` | Closes your outstanding test dialogue. |
| `/nt remove` | Removes the test NPC. |
| `/nt editor` | As an operator in Creative mode, enables native editing and opens the editor. The initial command button grants one diamond to `@initiator`. Name, text, skin and command edits update the shared NPC. |
| `/nt native` | Shows the NPC's current stored scene, including native edits. Use Survival mode to test its commands. |
| `/nt lock` | Disables further in-game edits without discarding the stored scene. |

Results appear in chat and the server log. Disconnecting with an open scene should log DISCONNECT.
Use two clients near the same NPC for the shared-viewer test. Other players must close unrelated UI first.
The timed tests stop if you select a button or close the scene before the two seconds expire.
The plugin removes its NPC when the server shuts down.
NPCs not removed by a plugin retain their editor policy, skin and dialogue with their entity data.
