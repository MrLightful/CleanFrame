/* Android TV adapter for CleanFrame's shared ES5 runtime. */
(function () {
  'use strict';
  var native = window.CleanFrameAndroid;
  var favourites = [
    { id: 'youtube', name: 'YouTube', appId: 'com.google.android.youtube.tv', mark: true },
    { id: 'spotify', name: 'Spotify', appId: 'com.spotify.tv.android', mark: true },
    { id: 'netflix', name: 'Netflix', appId: 'com.netflix.ninja', mark: true },
    { id: 'stremio', name: 'Stremio', appId: 'com.stremio.one', mark: true }
  ];

  function launchApp(id, done) {
    var error = native.launch(id);
    done(error ? { message: error } : null);
  }

  function apps(done) {
    var entries;
    try { entries = JSON.parse(native.apps()); }
    catch (err) { done({ message: 'Could not read installed Android TV apps.' }); return; }
    entries.forEach(function (entry) {
      favourites.some(function (app) {
        if (entry.appId !== app.appId) return false;
        entry.brand = app.id;
        return true;
      });
    });
    done(null, entries);
  }

  function home(done) {
    var error = native.leave();
    done(error ? { message: error } : null);
  }

  function sources(done) { done(null, []); }
  function appArtwork(id) { return '/android-app-artwork/' + encodeURIComponent(id) + '.png'; }

  window.FrameDevice = {
    platform: 'android-tv', defaultApps: favourites,
    launchApp: launchApp, apps: apps, home: home, homeLabel: function () { return native.homeLabel(); }, sources: sources,
    appArtwork: appArtwork, cancelSource: function () {}
  };
}());
