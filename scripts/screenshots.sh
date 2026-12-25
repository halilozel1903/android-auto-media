#!/usr/bin/env bash
# Captures README screenshots of the Tidewave sample's phone screen on a running emulator (pixel_7).
#
# What is captured: the phone app, which browses PlaybackService (the MediaLibraryService Android Auto connects to)
# through a Media3 MediaBrowser and draws the tree it gets back: tabs, content style hints, group titles, completion
# status, badges, search and the player. All content is bundled demo content: invented shows and albums, artwork drawn
# by the app and audio it synthesizes. Nothing is loaded from the network.
#
# What is not captured: Android Auto itself. The Desktop Head Unit needs the Android Auto app with its head unit
# server running on the device, which CI emulators don't have, so there is no car screenshot (and no imitation of one).
#
# The sample opens each place in the tree from the `scene` extra and logs SCENE_READY once the screen's children and
# their artwork have loaded through the service, or SCENE_FAILED when something could not be loaded. A scene that
# fails or never becomes ready fails the run. Every capture is also checked for the expected text and a blank image.
#
#   bash scripts/screenshots.sh
set -euo pipefail
source "$(dirname "$0")/screenshot-lib.sh"

# The text each scene must show; the capture fails without it.
expected_text() {
  case "$1" in
    home) echo "Continue listening" ;;
    podcasts) echo "Small Engines" ;;
    show) echo "Low Tide Market" ;;
    paging) echo "Episodes 11–20" ;;
    music) echo "Synthwave" ;;
    album) echo "Up All Night" ;;
    search) echo "Midnight Noodles" ;;
    nowplaying) echo "Now playing" ;;
  esac
}

shoot() {
  local scene="$1" name="$2"
  fresh_launch --es scene "$scene"
  wait_for_scene "$scene"
  capture "$name" "$(expected_text "$scene")"
}

install_sample
set_night_mode light
for scene in home podcasts show paging music album search nowplaying; do
  shoot "$scene" "phone-$scene"
done

set_night_mode dark
shoot home "phone-home-dark"
set_night_mode light
