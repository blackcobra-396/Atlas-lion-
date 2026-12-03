import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

interface ReleaseData {
  version: string | null;
  releaseDate: string | null;
  apkUrl: string | null;
  apkSize: string | null;
  isPublished: boolean;
}

export const DistributionPage: React.FC = () => {
  const [activeTab, setActiveTab] = useState<'android' | 'tv' | 'pwa' | 'specs' | 'pipeline'>('android');
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [isInstallable, setIsInstallable] = useState(false);
  const [releaseData, setReleaseData] = useState<ReleaseData>({
    version: null,
    releaseDate: null,
    apkUrl: null,
    apkSize: null,
    isPublished: false
  });
  const [isCheckingRelease, setIsCheckingRelease] = useState(true);

  // Capture PWA installation prompt
  useEffect(() => {
    const handleBeforeInstall = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
      setIsInstallable(true);
    };

    window.addEventListener('beforeinstallprompt', handleBeforeInstall);
    return () => window.removeEventListener('beforeinstallprompt', handleBeforeInstall);
  }, []);

  // Check for real GitHub Release if VITE_GITHUB_REPO is configured
  useEffect(() => {
    const checkGitHubRelease = async () => {
      const repo = import.meta.env.VITE_GITHUB_REPO;
      if (!repo || repo === 'your-github-username/atlas-lion') {
        setIsCheckingRelease(false);
        return;
      }

      try {
        const response = await fetch(`https://api.github.com/repos/${repo}/releases/latest`);
        if (response.ok) {
          const data = await response.json();
          const apkAsset = data.assets?.find((a: any) => a.name.endsWith('.apk'));
          if (apkAsset) {
            const sizeInMb = (apkAsset.size / (1024 * 1024)).toFixed(1);
            const dateStr = new Date(data.published_at).toLocaleDateString('en-US', {
              year: 'numeric',
              month: 'long',
              day: 'numeric'
            });

            setReleaseData({
              version: data.tag_name || 'v1.0.0',
              releaseDate: dateStr,
              apkUrl: apkAsset.browser_download_url,
              apkSize: `${sizeInMb} MB`,
              isPublished: true
            });
          }
        }
      } catch (err) {
        console.info('[DistributionPage] No active release found on GitHub API:', err);
      } finally {
        setIsCheckingRelease(false);
      }
    };

    checkGitHubRelease();
  }, []);

  const handleInstallPWA = async () => {
    if (!deferredPrompt) return;
    deferredPrompt.prompt();
    const { outcome } = await deferredPrompt.userChoice;
    if (outcome === 'accepted') {
      setIsInstallable(false);
    }
    setDeferredPrompt(null);
  };

  return (
    <div className="min-h-screen bg-atlas-black text-white p-4 md:p-8">
      <div className="max-w-5xl mx-auto space-y-6">
        {/* Breadcrumb & Navigation */}
        <div className="flex items-center justify-between">
          <Link
            to="/home"
            className="inline-flex items-center space-x-2 text-sm text-gray-400 hover:text-atlas-gold transition-colors"
          >
            <span>&larr;</span>
            <span>Return to Streaming Portal</span>
          </Link>
          <div className="flex items-center space-x-2">
            <span className={`w-2.5 h-2.5 rounded-full ${releaseData.isPublished ? 'bg-emerald-500' : 'bg-amber-500'} animate-pulse`}></span>
            <span className="text-xs font-mono text-gray-400">
              {releaseData.isPublished
                ? `${releaseData.version} Published Release`
                : 'v1.0.0 (Build 1) Local Verified'}
            </span>
          </div>
        </div>

        {/* Hero Header */}
        <div className="relative overflow-hidden rounded-2xl border border-atlas-gold/40 bg-gradient-to-b from-atlas-surface to-atlas-black p-6 md:p-8">
          <div className="absolute -top-24 -right-24 w-72 h-72 bg-atlas-gold/10 rounded-full blur-3xl pointer-events-none"></div>
          <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-6">
            <div className="space-y-2">
              <div className="inline-flex items-center space-x-2 px-3 py-1 rounded-full bg-atlas-violet/20 border border-atlas-violet/50 text-xs font-bold text-atlas-gold tracking-wider">
                <span>ATLAS LION MULTI-PLATFORM ECOSYSTEM</span>
              </div>
              <h1 className="text-2xl md:text-4xl font-extrabold tracking-tight text-white">
                Download & Client Distribution Hub
              </h1>
              <p className="text-sm md:text-base text-gray-400 max-w-2xl">
                Universal streaming client for Android smartphones, tablets, Android TV, TV Boxes, and Progressive Web Apps (PWA). No app store lock-in.
              </p>
            </div>

            <div className="flex flex-col sm:flex-row gap-3">
              {releaseData.isPublished && releaseData.apkUrl ? (
                <a
                  href={releaseData.apkUrl}
                  download
                  className="px-5 py-3 rounded-xl bg-atlas-gold text-black font-extrabold text-sm hover:bg-yellow-400 transition-all shadow-lg shadow-atlas-gold/20 flex items-center justify-center space-x-2"
                >
                  <span>Download APK ({releaseData.apkSize})</span>
                </a>
              ) : (
                <div className="px-5 py-3 rounded-xl bg-atlas-surface border border-atlas-gold/50 text-gray-300 text-xs flex flex-col justify-center">
                  <span className="font-bold text-atlas-gold text-xs">Production Release APK:</span>
                  <span className="text-[11px] text-gray-400">
                    {isCheckingRelease ? 'Checking release status...' : 'Not yet published on GitHub'}
                  </span>
                </div>
              )}

              {isInstallable && (
                <button
                  onClick={handleInstallPWA}
                  className="px-5 py-3 rounded-xl bg-atlas-violet text-white font-bold text-sm hover:bg-purple-600 transition-all border border-atlas-violet-light flex items-center justify-center space-x-2"
                >
                  <span>Install Desktop PWA</span>
                </button>
              )}
            </div>
          </div>
        </div>

        {/* Tab Navigation */}
        <div className="flex overflow-x-auto space-x-2 border-b border-atlas-border pb-2">
          {[
            { id: 'android', label: 'Android Mobile' },
            { id: 'tv', label: 'Android TV & Box TV' },
            { id: 'pwa', label: 'Web & PWA (iOS / Desktop)' },
            { id: 'specs', label: 'System Requirements' },
            { id: 'pipeline', label: 'GitHub CI/CD Automation' }
          ].map((tab) => (
            <button
              key={tab.id}
              onClick={() => setActiveTab(tab.id as any)}
              className={`px-4 py-2.5 rounded-lg text-sm font-bold whitespace-nowrap transition-all ${
                activeTab === tab.id
                  ? 'bg-atlas-gold text-black shadow-md'
                  : 'bg-atlas-surface text-gray-400 hover:text-white hover:bg-atlas-surface/80 border border-atlas-border'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {/* TAB CONTENTS */}
        {activeTab === 'android' && (
          <div className="grid md:grid-cols-2 gap-6">
            <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6 space-y-4">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-lg bg-atlas-gold/10 border border-atlas-gold/40 flex items-center justify-center text-atlas-gold font-bold">
                  APK
                </div>
                <div>
                  <h3 className="font-bold text-white text-lg">Direct APK Sideloading</h3>
                  <p className="text-xs text-gray-400">Package: com.aistudio.atlaslion.app</p>
                </div>
              </div>

              {/* Release Status Notification Card */}
              {releaseData.isPublished && releaseData.apkUrl ? (
                <div className="p-4 rounded-lg bg-emerald-950/40 border border-emerald-500/50 space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold text-emerald-400">Official Production Release Live</span>
                    <span className="text-xs text-gray-400">{releaseData.releaseDate}</span>
                  </div>
                  <div className="text-sm font-semibold text-white">Version: {releaseData.version}</div>
                  <div className="text-xs text-gray-300">Package Size: {releaseData.apkSize}</div>
                  <a
                    href={releaseData.apkUrl}
                    download
                    className="mt-2 inline-flex items-center space-x-2 px-4 py-2 bg-emerald-500 text-black text-xs font-bold rounded-lg hover:bg-emerald-400 transition-colors"
                  >
                    <span>Download Official Signed APK</span>
                  </a>
                </div>
              ) : (
                <div className="p-4 rounded-lg bg-amber-950/30 border border-amber-500/40 space-y-2">
                  <div className="flex items-center space-x-2">
                    <span className="text-amber-400 text-sm">⚠</span>
                    <span className="text-xs font-bold text-amber-400">No Production Release Published Yet</span>
                  </div>
                  <p className="text-xs text-gray-300 leading-relaxed">
                    The GitHub Actions automated release pipeline is configured in <code className="text-atlas-gold">.github/workflows/build-deploy.yml</code>.
                    Once you push a version tag (e.g. <code className="text-atlas-gold">v1.0.0</code>) and configure the signing secrets, the official signed APK will be published and automatically linked here.
                  </p>
                  <p className="text-[11px] text-gray-400">
                    Local container status: <strong>Debug APK verified (23 MB)</strong> at <code className="text-gray-300">app/build/outputs/apk/debug/app-debug.apk</code>.
                  </p>
                </div>
              )}

              <div className="space-y-3 text-sm text-gray-300 pt-2">
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-violet text-white text-xs font-bold flex items-center justify-center">1</span>
                  <p>Obtain the verified APK file from your published GitHub Release or customer portal.</p>
                </div>
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-violet text-white text-xs font-bold flex items-center justify-center">2</span>
                  <p>When prompted by Android, go to <strong>Settings &gt; Security &gt; Install Unknown Apps</strong> and toggle Chrome or your File Manager to <em>Allowed</em>.</p>
                </div>
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-violet text-white text-xs font-bold flex items-center justify-center">3</span>
                  <p>Tap <strong>Install</strong>. Launch ATLAS LION and authenticate with subscriber credentials.</p>
                </div>
              </div>
            </div>

            <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6 space-y-4">
              <h3 className="font-bold text-white text-lg">App Integrity & Security</h3>
              <p className="text-sm text-gray-400">
                ATLAS LION Android client conforms strictly to modern security standards:
              </p>
              <ul className="space-y-2 text-sm text-gray-300">
                <li className="flex items-center space-x-2">
                  <span className="text-emerald-400">✓</span>
                  <span>Zero broad storage permissions requested (Google Play compliant).</span>
                </li>
                <li className="flex items-center space-x-2">
                  <span className="text-emerald-400">✓</span>
                  <span>Hardware-accelerated H.264 / HEVC video decoding.</span>
                </li>
                <li className="flex items-center space-x-2">
                  <span className="text-emerald-400">✓</span>
                  <span>Isolated upstream credentials protected from subscriber decompilation.</span>
                </li>
                <li className="flex items-center space-x-2">
                  <span className="text-emerald-400">✓</span>
                  <span>SHA-256 integrity checksum verification on every published release.</span>
                </li>
              </ul>
            </div>
          </div>
        )}

        {activeTab === 'tv' && (
          <div className="space-y-6">
            <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6">
              <h3 className="font-bold text-white text-lg mb-2">Android TV & TV Box Installation Methods</h3>
              <p className="text-sm text-gray-400 mb-6">
                ATLAS LION includes native Leanback launcher intent (<code className="text-atlas-gold">android.intent.category.LEANBACK_LAUNCHER</code>) and 16:9 banner support.
              </p>

              <div className="grid md:grid-cols-3 gap-6">
                <div className="border border-atlas-border bg-atlas-black/50 rounded-xl p-5 space-y-3">
                  <div className="text-atlas-gold font-bold text-sm tracking-wide">METHOD 1: DOWNLOADER APP</div>
                  <h4 className="font-bold text-white">Downloader by AFTVnews</h4>
                  <p className="text-xs text-gray-400 leading-relaxed">
                    1. Open the Downloader app on your TV Box.<br/>
                    2. In the URL bar, enter your published release APK direct link or assigned shortcode.<br/>
                    3. Click 'Go' to download the APK and select 'Install'.
                  </p>
                </div>

                <div className="border border-atlas-border bg-atlas-black/50 rounded-xl p-5 space-y-3">
                  <div className="text-atlas-gold font-bold text-sm tracking-wide">METHOD 2: USB FLASH DRIVE</div>
                  <h4 className="font-bold text-white">USB Drive Sideload</h4>
                  <p className="text-xs text-gray-400 leading-relaxed">
                    1. Copy the APK to a USB flash drive (FAT32/exFAT).<br/>
                    2. Plug the USB into your TV Box USB port.<br/>
                    3. Open the TV File Manager or 'App Installer' to install.
                  </p>
                </div>

                <div className="border border-atlas-border bg-atlas-black/50 rounded-xl p-5 space-y-3">
                  <div className="text-atlas-gold font-bold text-sm tracking-wide">METHOD 3: ADB WIRELESS</div>
                  <h4 className="font-bold text-white">ADB Command Line</h4>
                  <p className="text-xs text-gray-400 leading-relaxed">
                    1. Enable Developer Options on TV.<br/>
                    2. Run from your computer terminal:<br/>
                    <code className="text-atlas-gold text-[11px] block mt-1 bg-black p-1.5 rounded">
                      adb connect 192.168.1.50:5555<br/>
                      adb install -r atlas-lion.apk
                    </code>
                  </p>
                </div>
              </div>
            </div>

            <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6">
              <h3 className="font-bold text-white text-lg mb-2">Remote Control & D-Pad Optimization</h3>
              <p className="text-sm text-gray-400">
                Every UI card and button features visible focus highlights:
              </p>
              <div className="mt-4 grid sm:grid-cols-2 md:grid-cols-4 gap-4 text-center">
                <div className="p-3 bg-atlas-black rounded-lg border border-atlas-border">
                  <div className="text-atlas-gold font-bold text-base">Directional Keys</div>
                  <div className="text-xs text-gray-400 mt-1">Up / Down / Left / Right grid navigation</div>
                </div>
                <div className="p-3 bg-atlas-black rounded-lg border border-atlas-border">
                  <div className="text-atlas-gold font-bold text-base">Center / OK Key</div>
                  <div className="text-xs text-gray-400 mt-1">Instant play & select trigger</div>
                </div>
                <div className="p-3 bg-atlas-black rounded-lg border border-atlas-border">
                  <div className="text-atlas-gold font-bold text-base">Back Button</div>
                  <div className="text-xs text-gray-400 mt-1">Hierarchical catalog dismissal</div>
                </div>
                <div className="p-3 bg-atlas-black rounded-lg border border-atlas-border">
                  <div className="text-atlas-gold font-bold text-base">Focus Feedback</div>
                  <div className="text-xs text-gray-400 mt-1">1.05x scale + Gold #D4AF37 border</div>
                </div>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'pwa' && (
          <div className="grid md:grid-cols-2 gap-6">
            <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6 space-y-4">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-lg bg-atlas-violet/20 border border-atlas-violet flex items-center justify-center text-atlas-gold font-bold">
                  iOS
                </div>
                <div>
                  <h3 className="font-bold text-white text-lg">Apple iOS (iPhone & iPad)</h3>
                  <p className="text-xs text-gray-400">Install via Safari in under 15 seconds</p>
                </div>
              </div>

              <div className="space-y-3 text-sm text-gray-300">
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-gold text-black text-xs font-bold flex items-center justify-center">1</span>
                  <p>Open this streaming portal in Apple <strong>Safari</strong>.</p>
                </div>
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-gold text-black text-xs font-bold flex items-center justify-center">2</span>
                  <p>Tap the <strong>Share</strong> icon (the square with an arrow pointing up).</p>
                </div>
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-gold text-black text-xs font-bold flex items-center justify-center">3</span>
                  <p>Scroll down and tap <strong>Add to Home Screen</strong>. Tap 'Add' to confirm.</p>
                </div>
              </div>

              <p className="text-xs text-gray-400 italic">
                Launches without the Safari URL bar, providing a native full-screen streaming experience.
              </p>
            </div>

            <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6 space-y-4">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-lg bg-atlas-gold/20 border border-atlas-gold flex items-center justify-center text-atlas-gold font-bold">
                  PC
                </div>
                <div>
                  <h3 className="font-bold text-white text-lg">Desktop (Chrome / Edge / Mac)</h3>
                  <p className="text-xs text-gray-400">Chromium Progressive Web App</p>
                </div>
              </div>

              <div className="space-y-3 text-sm text-gray-300">
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-gold text-black text-xs font-bold flex items-center justify-center">1</span>
                  <p>Look for the <strong>Install</strong> icon on the right side of your browser address bar.</p>
                </div>
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-gold text-black text-xs font-bold flex items-center justify-center">2</span>
                  <p>Click <strong>Install ATLAS LION</strong> to create a dedicated desktop window and dock icon.</p>
                </div>
                <div className="flex items-start space-x-3">
                  <span className="flex-shrink-0 w-6 h-6 rounded-full bg-atlas-gold text-black text-xs font-bold flex items-center justify-center">3</span>
                  <p>Service Worker (<code className="text-atlas-gold">/sw.js</code>) caches navigation for immediate zero-latency launch.</p>
                </div>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'specs' && (
          <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6 space-y-4">
            <h3 className="font-bold text-white text-lg">System Specifications & Compatibility</h3>
            <p className="text-sm text-gray-400">
              Tested across wide hardware matrices to guarantee stability on both flagship devices and affordable TV boxes.
            </p>

            <div className="overflow-x-auto mt-4">
              <table className="w-full text-left text-xs border border-atlas-border">
                <thead className="bg-atlas-black/70 text-atlas-gold">
                  <tr>
                    <th className="p-3">Platform</th>
                    <th className="p-3">Minimum Version</th>
                    <th className="p-3">Recommended Hardware</th>
                    <th className="p-3">Video Codecs</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-atlas-border text-gray-300">
                  <tr>
                    <td className="p-3 font-bold text-white">Android TV / Box TV</td>
                    <td className="p-3">Android 7.0 (API 24)</td>
                    <td className="p-3">2 GB RAM, Amlogic S905X / Rockchip RK3328</td>
                    <td className="p-3">HEVC / H.265 Main 10, H.264, VP9</td>
                  </tr>
                  <tr>
                    <td className="p-3 font-bold text-white">Android Smartphone / Tablet</td>
                    <td className="p-3">Android 7.0+</td>
                    <td className="p-3">Octa-Core, 3 GB RAM</td>
                    <td className="p-3">Hardware HEVC / AVC / VP9 / AV1</td>
                  </tr>
                  <tr>
                    <td className="p-3 font-bold text-white">Apple iOS (iPhone/iPad)</td>
                    <td className="p-3">iOS 14.0+</td>
                    <td className="p-3">Safari / WebKit engine</td>
                    <td className="p-3">HLS (.m3u8), Native H.264 / HEVC</td>
                  </tr>
                  <tr>
                    <td className="p-3 font-bold text-white">Desktop Computers</td>
                    <td className="p-3">Chrome 90+, Edge 90+, Safari 14+</td>
                    <td className="p-3">Dual-Core CPU, 4 GB RAM</td>
                    <td className="p-3">HTML5 Media Source Extensions (MSE)</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        )}

        {activeTab === 'pipeline' && (
          <div className="bg-atlas-surface border border-atlas-border rounded-xl p-6 space-y-4">
            <h3 className="font-bold text-white text-lg">GitHub Actions Release Pipeline Architecture</h3>
            <p className="text-sm text-gray-400">
              Configured in <code className="text-atlas-gold">.github/workflows/build-deploy.yml</code>:
            </p>

            <div className="space-y-3 text-sm text-gray-300">
              <div className="p-4 bg-atlas-black rounded-lg border border-atlas-border">
                <span className="text-atlas-gold font-bold">1. Multi-Suite Testing:</span> Runs Cloud Functions security test suite (12 tests) and Android JVM tests (<code className="text-atlas-gold">SecurityAndSubscriptionTest</code>) prior to packaging.
              </div>
              <div className="p-4 bg-atlas-black rounded-lg border border-atlas-border">
                <span className="text-atlas-gold font-bold">2. Trigger on Release Tags:</span> Triggers automatically on version tags like <code className="text-atlas-gold">v1.0.0</code> or pushes to <code className="text-atlas-gold">main</code>.
              </div>
              <div className="p-4 bg-atlas-black rounded-lg border border-atlas-border">
                <span className="text-atlas-gold font-bold">3. Keystore Security Gate:</span> Requires <code className="text-atlas-gold">ANDROID_KEYSTORE_BASE64</code>, <code className="text-atlas-gold">STORE_PASSWORD</code>, and <code className="text-atlas-gold">KEY_PASSWORD</code>. Fails safely if missing — never publishes unsigned binaries.
              </div>
              <div className="p-4 bg-atlas-black rounded-lg border border-atlas-border">
                <span className="text-atlas-gold font-bold">4. Signature Verification & Checksums:</span> Validates APK signature using <code className="text-atlas-gold">apksigner</code> and generates SHA-256 checksums before publishing.
              </div>
              <div className="p-4 bg-atlas-black rounded-lg border border-atlas-border">
                <span className="text-atlas-gold font-bold">5. Official GitHub Release:</span> Uses <code className="text-atlas-gold">softprops/action-gh-release@v2</code> to publish the production release with downloadable APK and checksum assets.
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
