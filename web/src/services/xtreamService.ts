import { XtreamCredentials, XtreamAccountInfo, XtreamLiveStream, XtreamVodStream, XtreamCategory } from '../types';

const STORAGE_KEY_CREDS = 'atlas_xtream_credentials';
const STORAGE_KEY_META = 'atlas_xtream_meta';
const SESSION_KEY_CREDS = 'atlas_xtream_session_creds';
const SESSION_KEY_META = 'atlas_xtream_session_meta';

export class XtreamService {
  normalizeServerUrl(url: string): string {
    let clean = url.trim();
    if (!clean.startsWith('http://') && !clean.startsWith('https://')) {
      clean = `http://${clean}`;
    }
    while (clean.endsWith('/')) {
      clean = clean.slice(0, -1);
    }
    return clean;
  }

  async authenticate(credentials: XtreamCredentials): Promise<XtreamAccountInfo> {
    const server = this.normalizeServerUrl(credentials.serverUrl);
    const targetUrl = `${server}/player_api.php?username=${encodeURIComponent(credentials.username)}&password=${encodeURIComponent(credentials.password)}`;

    const controller = new AbortController();
    const timeout = setTimeout(() => controller.abort(), 15000);

    try {
      const response = await fetch(targetUrl, { signal: controller.signal });
      clearTimeout(timeout);

      if (!response.ok) {
        throw new Error(`Erreur serveur HTTP ${response.status}`);
      }

      const data = await response.json();
      const userInfo = data.user_info;
      const serverInfo = data.server_info;

      if (!userInfo) {
        throw new Error("Réponse Xtream Codes invalide : données utilisateur manquantes");
      }

      const authFlag = userInfo.auth;
      const status = userInfo.status || 'Active';
      if (authFlag === 0 || authFlag === false || status.toLowerCase() === 'disabled') {
        throw new Error("Identifiants incorrects ou compte désactivé par le fournisseur");
      }

      let expDateUnix: number | null = null;
      let expFormatted = "Illimitée";

      if (userInfo.exp_date && userInfo.exp_date !== "null") {
        const parsed = parseInt(userInfo.exp_date, 10);
        if (!isNaN(parsed) && parsed > 0) {
          expDateUnix = parsed;
          const date = new Date(parsed * 1000);
          expFormatted = date.toISOString().split('T')[0];
        }
      }

      const maxCons = parseInt(userInfo.max_connections || '1', 10);
      const activeCons = parseInt(userInfo.active_cons || '0', 10);

      const accountInfo: XtreamAccountInfo = {
        username: userInfo.username || credentials.username,
        status: status,
        expDateUnix: expDateUnix,
        expDateFormatted: expFormatted,
        isTrial: userInfo.is_trial === 1 || userInfo.is_trial === '1',
        activeConnections: isNaN(activeCons) ? 0 : activeCons,
        maxConnections: isNaN(maxCons) ? 1 : maxCons,
        serverProtocol: serverInfo?.server_protocol || 'http',
        serverUrl: serverInfo?.url || server,
        serverPort: String(serverInfo?.port || '80'),
        timezone: serverInfo?.timezone || 'UTC'
      };

      // Handle session persistence according to user consent
      this.saveCredentials(credentials);
      this.saveAccountMeta(accountInfo, credentials.rememberMe);

      return accountInfo;
    } catch (err: any) {
      clearTimeout(timeout);
      if (err.name === 'AbortError') {
        throw new Error("Délai de connexion dépassé (15s). Vérifiez l'adresse DNS du serveur.");
      }
      // Never expose the full query string or password in error messages
      const safeMessage = (err.message && !err.message.includes('password='))
        ? err.message
        : "Impossible de joindre le serveur IPTV.";
      throw new Error(safeMessage);
    }
  }

  async getLiveStreams(credentials: XtreamCredentials): Promise<XtreamLiveStream[]> {
    const server = this.normalizeServerUrl(credentials.serverUrl);
    const targetUrl = `${server}/player_api.php?username=${encodeURIComponent(credentials.username)}&password=${encodeURIComponent(credentials.password)}&action=get_live_streams`;

    const res = await fetch(targetUrl);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    if (!Array.isArray(data)) return [];

    return data.map((item: any) => ({
      num: item.num || 0,
      name: item.name || 'Chaîne en direct',
      streamType: item.stream_type || 'live',
      streamId: item.stream_id,
      streamIcon: item.stream_icon || null,
      epgChannelId: item.epg_channel_id || null,
      categoryId: item.category_id || null,
      directSource: item.direct_source || ''
    }));
  }

  async getVodStreams(credentials: XtreamCredentials): Promise<XtreamVodStream[]> {
    const server = this.normalizeServerUrl(credentials.serverUrl);
    const targetUrl = `${server}/player_api.php?username=${encodeURIComponent(credentials.username)}&password=${encodeURIComponent(credentials.password)}&action=get_vod_streams`;

    const res = await fetch(targetUrl);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    if (!Array.isArray(data)) return [];

    return data.map((item: any) => ({
      num: item.num || 0,
      name: item.name || 'Vidéo à la demande',
      streamType: item.stream_type || 'movie',
      streamId: item.stream_id,
      streamIcon: item.stream_icon || null,
      rating: item.rating || null,
      categoryId: item.category_id || null,
      containerExtension: item.container_extension || 'mp4',
      directSource: item.direct_source || ''
    }));
  }

  private async getCategories(credentials: XtreamCredentials, action: string): Promise<XtreamCategory[]> {
    const server = this.normalizeServerUrl(credentials.serverUrl);
    const targetUrl = `${server}/player_api.php?username=${encodeURIComponent(credentials.username)}&password=${encodeURIComponent(credentials.password)}&action=${action}`;

    const res = await fetch(targetUrl);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    if (!Array.isArray(data)) return [];

    return data
      .filter((item: any) => item && item.category_id)
      .map((item: any) => ({
        categoryId: String(item.category_id),
        categoryName: String(item.category_name || ''),
        parentId: typeof item.parent_id === 'number' ? item.parent_id : 0
      }));
  }

  async getLiveCategories(credentials: XtreamCredentials): Promise<XtreamCategory[]> {
    return this.getCategories(credentials, 'get_live_categories');
  }

  async getVodCategories(credentials: XtreamCredentials): Promise<XtreamCategory[]> {
    return this.getCategories(credentials, 'get_vod_categories');
  }

  async getSeriesCategories(credentials: XtreamCredentials): Promise<XtreamCategory[]> {
    return this.getCategories(credentials, 'get_series_categories');
  }

  async getSeriesStreams(credentials: XtreamCredentials): Promise<XtreamVodStream[]> {
    const server = this.normalizeServerUrl(credentials.serverUrl);
    const targetUrl = `${server}/player_api.php?username=${encodeURIComponent(credentials.username)}&password=${encodeURIComponent(credentials.password)}&action=get_series`;

    const res = await fetch(targetUrl);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    if (!Array.isArray(data)) return [];

    return data.map((item: any) => ({
      num: item.num || 0,
      name: item.name || 'Série',
      streamType: 'series',
      streamId: item.series_id || item.stream_id || 0,
      streamIcon: item.cover || item.stream_icon || null,
      rating: item.rating || null,
      categoryId: item.category_id ? String(item.category_id) : null,
      directSource: ''
    }));
  }

  async refreshCatalog(): Promise<boolean> {
    const credentials = this.getSavedCredentials();
    if (!credentials) return false;

    await this.authenticate(credentials);
    await Promise.all([
      this.getLiveCategories(credentials),
      this.getVodCategories(credentials),
      this.getSeriesCategories(credentials),
      this.getLiveStreams(credentials),
      this.getVodStreams(credentials),
      this.getSeriesStreams(credentials)
    ]);
    return true;
  }

  buildLiveStreamUrl(serverUrl: string, user: string, pass: string, streamId: number): string {
    const server = this.normalizeServerUrl(serverUrl);
    return `${server}/live/${encodeURIComponent(user)}/${encodeURIComponent(pass)}/${streamId}.ts`;
  }

  buildVodStreamUrl(serverUrl: string, user: string, pass: string, streamId: number, ext: string = 'mp4'): string {
    const server = this.normalizeServerUrl(serverUrl);
    return `${server}/movie/${encodeURIComponent(user)}/${encodeURIComponent(pass)}/${streamId}.${ext}`;
  }

  /**
   * If rememberMe is true: saves to localStorage.
   * If rememberMe is false: saves only to sessionStorage (destroyed on tab close)
   * and removes any persistent credentials.
   */
  saveCredentials(credentials: XtreamCredentials): void {
    try {
      if (credentials.rememberMe) {
        localStorage.setItem(STORAGE_KEY_CREDS, JSON.stringify(credentials));
        sessionStorage.removeItem(SESSION_KEY_CREDS);
      } else {
        sessionStorage.setItem(SESSION_KEY_CREDS, JSON.stringify(credentials));
        localStorage.removeItem(STORAGE_KEY_CREDS);
      }
    } catch {
      // storage unavailable or quota exceeded
    }
  }

  getSavedCredentials(): XtreamCredentials | null {
    try {
      // Check ephemeral session storage first
      const sessionSaved = sessionStorage.getItem(SESSION_KEY_CREDS);
      if (sessionSaved) return JSON.parse(sessionSaved);

      // Check persistent local storage
      const localSaved = localStorage.getItem(STORAGE_KEY_CREDS);
      if (localSaved) return JSON.parse(localSaved);

      return null;
    } catch {
      return null;
    }
  }

  /**
   * Complete purge of credentials and session data across both storages.
   */
  clearCredentials(): void {
    try {
      localStorage.removeItem(STORAGE_KEY_CREDS);
      localStorage.removeItem(STORAGE_KEY_META);
      sessionStorage.removeItem(SESSION_KEY_CREDS);
      sessionStorage.removeItem(SESSION_KEY_META);
    } catch {
      // storage unavailable
    }
  }

  saveAccountMeta(meta: XtreamAccountInfo, rememberMe: boolean = true): void {
    try {
      if (rememberMe) {
        localStorage.setItem(STORAGE_KEY_META, JSON.stringify(meta));
        sessionStorage.removeItem(SESSION_KEY_META);
      } else {
        sessionStorage.setItem(SESSION_KEY_META, JSON.stringify(meta));
        localStorage.removeItem(STORAGE_KEY_META);
      }
    } catch {
      // storage unavailable
    }
  }

  getSavedAccountMeta(): XtreamAccountInfo | null {
    try {
      const sessionMeta = sessionStorage.getItem(SESSION_KEY_META);
      if (sessionMeta) return JSON.parse(sessionMeta);

      const localMeta = localStorage.getItem(STORAGE_KEY_META);
      if (localMeta) return JSON.parse(localMeta);

      return null;
    } catch {
      return null;
    }
  }
}

export const xtreamService = new XtreamService();
