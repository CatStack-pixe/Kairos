#!/usr/bin/env bash
set -euo pipefail

version=$(sed -n 's/^versionName=//p' version.properties | tr -d '\r')
code=$(sed -n 's/^versionCode=//p' version.properties | tr -d '\r')
revision=$(git rev-parse HEAD | cut -c1-7)
out="$PWD/build/ios"
derived="$out/DerivedData"
mkdir -p "$out"

build_app() {
    xcodebuild -project iosApp/Kairos.xcodeproj -scheme Kairos \
        -configuration "$1" -destination "$2" -derivedDataPath "$derived" \
        MARKETING_VERSION="$version" CURRENT_PROJECT_VERSION="$code" \
        KAIROS_GIT_HASH="$revision" ARCHS=arm64 "${@:3}" build
}

case "$1" in
    simulator)
        udid=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
print(next(d["udid"] for runtime, group in devices.items()
           if ".iOS-" in runtime for d in group if d["name"].startswith("iPhone")))
')
        build_app Debug "platform=iOS Simulator,id=$udid"
        app="$derived/Build/Products/Debug-iphonesimulator/Kairos.app"
        xcrun simctl bootstatus "$udid" -b
        xcrun simctl install "$udid" "$app"
        launch=$(xcrun simctl launch "$udid" com.infinity.kairos)
        echo "$launch"
        sleep 10
        xcrun simctl spawn "$udid" launchctl list | awk -v pid="${launch##* }" \
            '$1 == pid && /com\.infinity\.kairos/ {print; alive=1} END {exit !alive}'
        ;;
    device)
        build_app Release "generic/platform=iOS" CODE_SIGNING_ALLOWED=NO
        app="$derived/Build/Products/Release-iphoneos/Kairos.app"
        test "$(plutil -extract CFBundleIdentifier raw "$app/Info.plist")" = com.infinity.kairos
        test "$(plutil -extract CFBundleShortVersionString raw "$app/Info.plist")" = "$version"
        test "$(plutil -extract KairosGitHash raw "$app/Info.plist")" = "$revision"
        xcrun lipo "$app/Kairos" -verify_arch arm64
        xcrun vtool -show-build "$app/Kairos" | grep -E 'platform IOS$'
        stage=$(mktemp -d)
        mkdir "$stage/Payload"
        ditto "$app" "$stage/Payload/Kairos.app"
        ipa="$out/Kairos-v$version-$revision-unsigned.ipa"
        ditto -c -k --norsrc --keepParent "$stage/Payload" "$ipa"
        unzip -tq "$ipa"
        ;;
    *) exit 2 ;;
esac
