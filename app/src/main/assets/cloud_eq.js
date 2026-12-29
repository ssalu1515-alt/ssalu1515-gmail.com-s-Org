// WaveDeck equalizer and 8D audio for the web players in the Cloud hub.
// Runs in every page and frame. It follows the live settings from WaveDeckBridge.soundConfig()
// and mirrors WaveDeckDsp.kt. A page is never left silent: media the browser does not let us
// process keeps playing unprocessed.
(function () {
  'use strict';
  if (window.__wavedeckEq || !window.AudioContext || !window.HTMLMediaElement) return;

  var OFF_KEY = '__wavedeckEqOff';
  var FREQS = [60, 150, 400, 1000, 2400];
  var SMOOTH = 0.03;
  var EAR_DELAY = 0.0006;
  var POLL_MS = 300;
  var CROSS_ORIGIN_CHECK_MS = 4000;

  var proto = HTMLMediaElement.prototype;
  var ctxProto = AudioContext.prototype;
  var nodeProto = AudioNode.prototype;
  var createSource = ctxProto.createMediaElementSource;
  var connect = nodeProto.connect;
  var disconnect = nodeProto.disconnect;
  var ctx = null; // WaveDeck's own context, for plain media elements
  var chain = null;
  var siteChains = new Map(); // context a site made itself (SoundCloud does) -> chain
  var config = null;
  var configText = '';
  var timer = 0;
  var playing = new Set();
  var infos = new WeakMap(); // element -> { state, src, askedFor }
  var offPage = []; // WeakRefs of every element seen, to find players that are not in the page

  function turnedOff() {
    try { return sessionStorage.getItem(OFF_KEY) === '1'; } catch (e) { return false; }
  }

  // Processing cannot be undone on a media element, so a page we would mute is reloaded without it.
  function giveUp() {
    try {
      sessionStorage.setItem(OFF_KEY, '1');
      if (sessionStorage.getItem(OFF_KEY) === '1') location.reload();
    } catch (e) {}
  }

  function readConfig() {
    var text = '';
    try { text = String(window.WaveDeckBridge.soundConfig()); } catch (e) { return false; }
    if (!text || text === configText) return false;
    try { config = JSON.parse(text); configText = text; } catch (e) { return false; }
    return true;
  }

  function isNeutral(c) {
    return !c || (c.bands.every(function (b) { return b === 0; }) &&
      c.bass === 0 && c.gain === 0 && c.wide === 0 && !c.spatial);
  }

  function glide(ctx, param, value) { param.setTargetAtTime(value, ctx.currentTime, SMOOTH); }

  function gainNode(ctx, value) {
    var g = ctx.createGain();
    g.gain.value = value;
    return g;
  }

  function shaper(ctx, fn) {
    var curve = new Float32Array(1025);
    for (var i = 0; i < curve.length; i++) curve[i] = fn(i / 512 - 1);
    var s = ctx.createWaveShaper();
    s.curve = curve;
    return s;
  }

  function filter(ctx, type, hz, q) {
    var f = ctx.createBiquadFilter();
    f.type = type;
    f.frequency.value = Math.min(hz, ctx.sampleRate * 0.4);
    f.Q.value = q;
    f.gain.value = 0;
    return f;
  }

  function link() {
    for (var i = 0; i + 1 < arguments.length; i++) arguments[i].connect(arguments[i + 1]);
  }

  function buildChain(ctx) {
    var input = gainNode(ctx, 1);
    input.channelCount = 2;
    input.channelCountMode = 'explicit';
    var bands = FREQS.map(function (hz) { return filter(ctx, 'peaking', hz, 0.9); });
    bands.push(filter(ctx, 'highshelf', 5000, 0));
    var bass = filter(ctx, 'peaking', 90, 0.7);
    var preamp = gainNode(ctx, 1);
    var last = input;
    bands.concat([bass, preamp]).forEach(function (n) { last.connect(n); last = n; });

    // Wider stereo: L + (L - R) * w/2 and R + (R - L) * w/2.
    var split = ctx.createChannelSplitter(2);
    var merge = ctx.createChannelMerger(2);
    var same = [gainNode(ctx, 1), gainNode(ctx, 1)];
    var cross = [gainNode(ctx, 0), gainNode(ctx, 0)];
    preamp.connect(split);
    for (var ch = 0; ch < 2; ch++) {
      split.connect(same[ch], ch);
      split.connect(cross[ch], ch);
      same[ch].connect(merge, 0, ch);
      cross[ch].connect(merge, 0, 1 - ch);
    }

    var dry = gainNode(ctx, 1);
    var out = gainNode(ctx, 1);
    link(merge, dry, out);

    // Peak limiter, so boosted bands do not clip. The trim cancels its automatic make-up gain.
    var limiter = ctx.createDynamicsCompressor();
    limiter.threshold.value = -2;
    limiter.knee.value = 0;
    limiter.ratio.value = 20;
    limiter.attack.value = 0.001;
    limiter.release.value = 0.08;
    var trim = gainNode(ctx, Math.pow(10, -1.14 / 20));
    link(out, limiter, trim);
    connect.call(trim, ctx.destination);

    return { input: input, bands: bands, bass: bass, preamp: preamp, same: same, cross: cross,
      wide: merge, dry: dry, out: out, trim: trim, spatial: null };
  }

  // Same circle around the head as WaveDeckDspCore.rotate(), made from audio nodes because many
  // sites' security rules block audio worklets.
  function buildSpatial(ctx, chain) {
    var sine = ctx.createOscillator();
    var cosine = ctx.createOscillator();
    cosine.setPeriodicWave(ctx.createPeriodicWave(
      new Float32Array([0, 1]), new Float32Array([0, 0]), { disableNormalization: true }));
    var pan = gainNode(ctx, 0);
    var behind = gainNode(ctx, 0);
    sine.connect(pan);
    link(cosine, shaper(ctx, function (x) { return Math.max(0, -x); }), behind);

    var split = ctx.createChannelSplitter(2);
    var merge = ctx.createChannelMerger(2);
    var mid = gainNode(ctx, 0.5);
    var side = gainNode(ctx, 0);
    var minusRight = gainNode(ctx, -1);
    var minusSide = gainNode(ctx, -1);
    chain.wide.connect(split);
    split.connect(mid, 0);
    split.connect(mid, 1);
    split.connect(side, 0);
    split.connect(minusRight, 1);
    link(minusRight, side, minusSide);

    [1, -1].forEach(function (sign, ch) { // the left ear is far when the sound is on the right
      var far = shaper(ctx, function (x) { return Math.max(0, sign * x); });
      pan.connect(far);

      var delay = ctx.createDelay(0.01);
      delay.delayTime.value = 0;
      var delayAmount = gainNode(ctx, EAR_DELAY);
      far.connect(delayAmount);
      delayAmount.connect(delay.delayTime);

      var level = gainNode(ctx, 0);
      var loudness = shaper(ctx, function (x) {
        return Math.cos((sign * x * 0.88 + 1) * Math.PI / 4) * Math.SQRT2;
      });
      pan.connect(loudness);
      loudness.connect(level.gain);

      var ear = gainNode(ctx, 1);
      link(mid, delay, level, ear);
      (ch === 0 ? side : minusSide).connect(ear);

      var farDull = gainNode(ctx, 0.6);
      var backDull = gainNode(ctx, 0.35);
      var dull = shaper(ctx, function (x) { return Math.min(0.8, Math.max(0, x)); });
      link(far, farDull, dull);
      link(behind, backDull, dull);
      var bright = gainNode(ctx, 1);
      var minusDull = gainNode(ctx, -1);
      dull.connect(minusDull);
      minusDull.connect(bright.gain);
      var soft = gainNode(ctx, 0);
      dull.connect(soft.gain);
      ear.connect(bright);
      bright.connect(merge, 0, ch);
      link(ear, filter(ctx, 'lowpass', 2500, -3), soft);
      soft.connect(merge, 0, ch);
    });

    var wet = gainNode(ctx, 0);
    link(merge, wet, chain.out);
    var start = ctx.currentTime + 0.02;
    sine.start(start);
    cosine.start(start);
    return { sine: sine, cosine: cosine, pan: pan, behind: behind, side: side, wet: wet };
  }

  function applyConfig() {
    if (!config) return;
    if (chain) applyTo(ctx, chain);
    siteChains.forEach(function (c, siteCtx) { applyTo(siteCtx, c); });
  }

  function applyTo(ctx, chain) {
    chain.bands.forEach(function (f, i) { glide(ctx, f.gain, config.bands[i] || 0); });
    glide(ctx, chain.bass.gain, config.bass);
    glide(ctx, chain.preamp.gain, Math.pow(10, config.gain / 20));
    chain.same.forEach(function (g) { glide(ctx, g.gain, 1 + config.wide / 2); });
    chain.cross.forEach(function (g) { glide(ctx, g.gain, -config.wide / 2); });
    if (config.spatial && !chain.spatial) chain.spatial = buildSpatial(ctx, chain);
    var s = chain.spatial;
    if (s) {
      var when = ctx.currentTime + 0.02;
      s.sine.frequency.setValueAtTime(1 / config.period, when);
      s.cosine.frequency.setValueAtTime(1 / config.period, when);
      glide(ctx, s.pan.gain, config.depth);
      glide(ctx, s.behind.gain, config.depth);
      glide(ctx, s.side.gain, 0.5 * (1 - 0.6 * config.depth));
      glide(ctx, s.wet.gain, config.spatial ? 1 : 0);
    }
    glide(ctx, chain.dry.gain, config.spatial ? 0 : 1);
  }

  // 'open': may be processed. 'other-site': the browser would mute it. 'none': nothing loaded yet.
  function access(el) {
    if (el.srcObject) return 'open';
    var src = el.currentSrc || el.src;
    if (!src) return 'none';
    if (/^(blob|data):/i.test(src) || el.crossOrigin !== null) return 'open';
    try { return new URL(src, location.href).origin === location.origin ? 'open' : 'other-site'; }
    catch (e) { return 'other-site'; }
  }

  // Files on another server may be processed only if that server allows it, so ask first.
  function askServer(el, info) {
    var src = el.currentSrc;
    info.state = 'asking';
    if (/\.m3u8(\?|$)/i.test(src)) { info.state = 'refused'; return; }
    var abort = new AbortController();
    var limit = setTimeout(function () { abort.abort(); }, CROSS_ORIGIN_CHECK_MS);
    fetch(src, { headers: { Range: 'bytes=0-1' }, credentials: 'omit', signal: abort.signal })
      .then(function (r) {
        clearTimeout(limit);
        abort.abort();
        if (!r.ok || el.currentSrc !== src) { info.state = r.ok ? 'new' : 'refused'; return; }
        var at = el.currentTime;
        var wasPlaying = !el.paused;
        el.crossOrigin = 'anonymous';
        info.askedFor = true;
        el.load();
        if (isFinite(at) && at > 0.5) el.currentTime = at;
        info.state = 'new';
        if (wasPlaying) el.play().catch(function () {});
      })
      .catch(function () { clearTimeout(limit); info.state = 'refused'; });
  }

  function attach(el) {
    var info = infos.get(el);
    if (!info || info.state === 'connected' || info.state === 'asking' || info.state === 'page') return;
    if (info.state === 'refused' && info.src === el.currentSrc) return;
    if (isNeutral(config) || turnedOff()) return;
    info.src = el.currentSrc;
    var allowed = access(el);
    if (allowed === 'none') return;
    if (allowed === 'other-site') { askServer(el, info); return; }
    if (!ctx) ctx = new AudioContext();
    if (ctx.state !== 'running') { // connecting now would mute the page; the timer tries again
      ctx.resume().catch(function () {});
      return;
    }
    if (!chain) { chain = buildChain(ctx); applyConfig(); }
    try {
      createSource.call(ctx, el).connect(chain.input);
      info.state = 'connected';
    } catch (e) {
      info.state = 'page'; // the site processes this element itself; see siteChain()
    }
  }

  function tick() {
    if (readConfig()) applyConfig();
    playing.forEach(function (el) {
      if (el.paused || el.ended) playing.delete(el); else attach(el);
    });
    if (ctx && ctx.state !== 'running' && playing.size) ctx.resume().catch(function () {});
    var siteRunning = false;
    siteChains.forEach(function (c, siteCtx) {
      if (siteCtx.state === 'closed') siteChains.delete(siteCtx);
      else if (siteCtx.state === 'running') siteRunning = true;
    });
    if (!playing.size && !siteRunning) { clearInterval(timer); timer = 0; }
  }

  function startTimer() {
    if (!timer) timer = setInterval(tick, POLL_MS);
    tick();
  }

  // Sites with their own audio processing: whatever they send to the speakers goes through
  // WaveDeck's chain first. Always inserted, because it cannot be added once sound is flowing.
  function siteChain(siteCtx) {
    var c = siteChains.get(siteCtx);
    if (!c) {
      readConfig();
      c = buildChain(siteCtx);
      siteChains.set(siteCtx, c);
      siteCtx.addEventListener('statechange', function () {
        if (siteCtx.state === 'running') startTimer();
      });
      applyConfig();
      startTimer();
    }
    return c;
  }

  function goesToSpeakers(node, target) {
    return target instanceof AudioDestinationNode && node.context instanceof AudioContext &&
      node.context !== ctx && !turnedOff();
  }

  nodeProto.connect = function (target, output) {
    if (goesToSpeakers(this, target)) {
      try {
        connect.call(this, siteChain(this.context).input, output || 0);
        return target;
      } catch (e) {}
    }
    return connect.apply(this, arguments);
  };

  nodeProto.disconnect = function (target) {
    if (target instanceof AudioDestinationNode && siteChains.has(this.context)) {
      var args = Array.prototype.slice.call(arguments);
      args[0] = siteChains.get(this.context).input;
      try { return disconnect.apply(this, args); } catch (e) {}
    }
    return disconnect.apply(this, arguments);
  };

  function onPlaying(e) {
    var el = e.target;
    if (!(el instanceof HTMLMediaElement)) return;
    watch(el);
    playing.add(el);
    startTimer();
  }

  function watch(el) {
    if (infos.has(el)) return;
    infos.set(el, { state: 'new', src: '', askedFor: false });
    el.addEventListener('playing', onPlaying);
    // Events of a player outside the page (SoundCloud's) never reach the document's listeners.
    offPage = offPage.filter(function (ref) { return ref.deref(); });
    offPage.push(new WeakRef(el));
    ['playing', 'pause', 'ended'].forEach(function (name) {
      el.addEventListener(name, function () {
        if (!el.isConnected && window.__wavedeckMediaChanged) window.__wavedeckMediaChanged(name === 'playing');
      });
    });
    el.addEventListener('loadedmetadata', function () {
      if (infos.get(el).state === 'connected' && access(el) === 'other-site') giveUp();
    });
    el.addEventListener('error', function () {
      var info = infos.get(el);
      if (!info.askedFor || !el.error || el.error.code !== 4) return;
      if (info.state === 'connected') giveUp(); else el.crossOrigin = null;
    });
  }

  // Many players use an <audio> element that is never added to the page, so hook play() too.
  var play = proto.play;
  proto.play = function () {
    try { watch(this); } catch (e) {}
    return play.apply(this, arguments);
  };
  document.addEventListener('playing', onPlaying, true);

  ctxProto.createMediaElementSource = function (el) {
    var info = infos.get(el);
    if (info && info.state === 'connected' && this !== ctx) giveUp();
    var node = createSource.apply(this, arguments);
    if (el instanceof HTMLMediaElement) { watch(el); infos.get(el).state = 'page'; }
    return node;
  };

  window.__wavedeckEq = {
    // Players that querySelectorAll cannot find, for WaveDeck's play/pause button.
    offPageMedia: function () {
      return offPage.map(function (ref) { return ref.deref(); })
        .filter(function (el) { return el && !el.isConnected && (el.currentSrc || el.srcObject); });
    },
    // For tests: what is happening right now.
    status: function () {
      return { context: ctx && ctx.state, config: config, off: turnedOff(),
        playing: Array.from(playing).map(function (el) { return infos.get(el).state; }) };
    },
    nodes: function () {
      if (chain) return { ctx: ctx, chain: chain };
      var first = siteChains.entries().next().value;
      return first ? { ctx: first[0], chain: first[1] } : {};
    },
  };

  // Media that started before this script ran.
  Array.prototype.forEach.call(document.querySelectorAll('video, audio'), function (el) {
    if (!el.paused) onPlaying({ target: el });
  });
})();
