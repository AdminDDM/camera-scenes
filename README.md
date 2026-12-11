# Camera Scenes

Camera Scenes lets you place cameras in Minecraft and switch between them instantly with hotkeys. It’s perfect for recording videos, streaming, or running an in-game show.

![The shot used for the Camera Scenes mod icon](screenshots/icon-shot.webp)

## Cameras and editor

* Save up to 50 cameras, with 5 slots on each of the 10 pages. Create a camera with a hotkey or by clicking an empty slot. It starts right where you’re looking from, with your current angle and field of view.
* Change a camera’s name, position (X/Y/Z), angle, field of view (1° to 179°), and hotkey. You can also move it to your current view or delete it after confirming.
* Set each camera’s hotkey in the mod menu. While setting it, press Delete to clear the key or Esc to cancel. Two cameras can’t use the same key, and keys already used for the mod’s main controls or for changing perspective can’t be assigned to a camera.

| Camera menu | Camera editor |
| :---: | :---: |
| [![Camera list and settings](screenshots/camera-menu.webp)](screenshots/camera-menu.webp) | [![Camera editor with position and hotkey settings](screenshots/camera-editor.webp)](screenshots/camera-editor.webp) |

## Viewing and switching cameras

* Open a camera with its hotkey, the **View** button in the menu, or by left clicking its marker in the world. Right click a marker to edit the camera. Each marker shows the camera’s name, where it’s pointing, and how wide its view is. It lights up when you aim at it.
* Jump straight from one camera to another. Walking or taking damage won’t shake the shot, and clicking or attacking won’t kick you out of camera view.
* Press Esc or the perspective key (F5 by default) to go back to your previous view. Pressing the same camera hotkey again also takes you back, unless you turn that option off in the menu.

### One setup, three angles

![Overview of the stage showing all three camera markers](screenshots/camera-setup.webp)

| Above | Close-up | Behind |
| :---: | :---: | :---: |
| [![View from above](screenshots/camera-angle-1.webp)](screenshots/camera-angle-1.webp) | [![Close-up view](screenshots/camera-angle-2.webp)](screenshots/camera-angle-2.webp) | [![View from behind](screenshots/camera-angle-3.webp)](screenshots/camera-angle-3.webp) |

## Controls, streamer mode, and saving

* By default, `-` creates a camera, `=` opens the menu, and Backspace toggles streamer mode. You can change all three keys in Minecraft’s controls settings.
* You can hide camera markers in the menu. They’re also hidden while you’re looking through a camera. Turn streamer mode on yourself or set it to turn on automatically when you switch to a camera.
* The mod saves your cameras, hotkeys, and settings in `config/camera-scenes.json`, so they’re still there when you restart Minecraft. A camera only works in the world or on the server where you made it, and in the same dimension.

## Interface languages

English, Russian, Spanish (Spain and Latin America), Portuguese (Brazil), German, French, Turkish, Simplified Chinese, Romanian, Polish, Ukrainian, Japanese, and Arabic.
