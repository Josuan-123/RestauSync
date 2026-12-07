import { useCallback, useEffect, useRef, useState } from 'react';
import { AppState, Platform } from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import NetInfo from '@react-native-community/netinfo';
import Constants from 'expo-constants';
import Zeroconf, { type Service } from 'react-native-zeroconf';
import { api } from './api';

const STORED_API = '@maison-fourchette/server-api';
const SERVER_NAME = 'Maison & Fourchette';
const CONTEXTS = ['/Gestion_restaurant', '/Gestion_restaurant-1.0-SNAPSHOT', ''];
const COMMON_PORTS = [8081, 8080, 8180];
export type ServerState = { apiBase: string | null; phase: 'searching' | 'connected' | 'offline'; address: string | null };
type SavedServer = { apiBase: string; address: string };

function ipv4Number(value: string): number | null {
  const parts = value.split('.').map(Number);
  if (parts.length !== 4 || parts.some(part => !Number.isInteger(part) || part < 0 || part > 255)) return null;
  return parts.reduce((result, part) => ((result << 8) | part) >>> 0, 0);
}

function apiUrl(ip: string, port: number, context: string): string {
  const prefix = !context || context === '/' ? '' : context.replace(/\/$/, '');
  return `http://${ip}:${port}${prefix}/api/v1`;
}

function expoHostIp(): string | null {
  const hostUri = Constants.expoConfig?.hostUri;
  if (!hostUri) return null;
  try {
    const host = new URL(`http://${hostUri}`).hostname;
    if (/^(\d{1,3}\.){3}\d{1,3}$/.test(host) && host !== '127.0.0.1') return host;
  } catch { /* Expo Go may provide no usable LAN host. */ }
  return null;
}

function subnetHosts(ip: string, mask: string | null): string[] {
  const address = ipv4Number(ip);
  if (address === null) return [];
  const maskNumber = mask ? ipv4Number(mask) : null;
  let networkMask = maskNumber ?? 0xffffff00;
  let network = (address & networkMask) >>> 0;
  let broadcast = (network | (~networkMask >>> 0)) >>> 0;
  if (broadcast - network > 512) {
    networkMask = 0xffffff00;
    network = (address & networkMask) >>> 0;
    broadcast = (network | 0xff) >>> 0;
  }
  const toIp = (number: number) => [number >>> 24, (number >>> 16) & 255, (number >>> 8) & 255, number & 255].join('.');
  const hosts: string[] = [];
  for (let host = network + 1; host < broadcast; host++) {
    if (host !== address) hosts.push(toIp(host));
  }
  return hosts;
}

async function isRestaurantApi(base: string, timeoutMs = 850): Promise<{ ok: boolean; reason: string }> {
  // Use XHR's native timeout instead of aborting fetch: React Native reports an
  // aborted fetch as a generic "request canceled", hiding the actual LAN error.
  return new Promise(resolve => {
    const request = new XMLHttpRequest();
    let settled = false;
    const finish = (result: { ok: boolean; reason: string }) => {
      if (settled) return;
      settled = true;
      resolve(result);
    };
    request.open('GET', `${base}/health`);
    request.timeout = timeoutMs;
    request.setRequestHeader('Accept', 'application/json');
    request.onload = () => {
      if (request.status < 200 || request.status >= 300) {
        finish({ ok: false, reason: `HTTP ${request.status}` });
        return;
      }
      try {
        const health = JSON.parse(request.responseText);
        finish(health?.status === 'ok' && health?.name === SERVER_NAME
          ? { ok: true, reason: 'API du restaurant joignable' }
          : { ok: false, reason: 'Réponse reçue, mais ce n’est pas l’API du restaurant' });
      } catch {
        finish({ ok: false, reason: 'Réponse serveur invalide (JSON attendu)' });
      }
    };
    request.onerror = () => finish({ ok: false, reason: 'Erreur réseau native (XHR)' });
    request.ontimeout = () => finish({ ok: false, reason: `Délai dépassé après ${timeoutMs} ms` });
    request.onabort = () => finish({ ok: false, reason: 'Requête annulée par le système' });
    try { request.send(); }
    catch (error) { finish({ ok: false, reason: error instanceof Error ? error.message : 'Échec du démarrage réseau' }); }
  });
}

export function useServerDiscovery() {
  const [server, setServer] = useState<ServerState>({ apiBase: null, phase: 'searching', address: null });
  const scannerRef = useRef<Zeroconf | null>(null);
  const activeServer = useRef<SavedServer | null>(null);
  const networkKey = useRef('');
  const scanning = useRef(false);
  const aliveRef = useRef(true);

  const saveServer = useCallback(async (base: string, address: string) => {
    const saved = { apiBase: base, address };
    activeServer.current = saved;
    setServer({ ...saved, phase: 'connected' });
    await AsyncStorage.setItem(STORED_API, JSON.stringify(saved)).catch(() => {});
  }, []);

  const verify = useCallback(async (base: string, address: string) => {
    try {
      const health = await api<{ status: string; name: string }>(base, '/health');
      if (health.status !== 'ok' || health.name !== SERVER_NAME) return false;
      await saveServer(base, address);
      return true;
    } catch {
      return false;
    }
  }, [saveServer]);

  const scanLan = useCallback(async () => {
    if (scanning.current || activeServer.current || !aliveRef.current) return;
    scanning.current = true;
    // Keep the offline message stable during periodic retries; only show searching
    // during the first scan or after a real network change.
    setServer(current => current.phase === 'connected' || current.phase === 'offline'
      ? current
      : { apiBase: null, phase: 'searching', address: null });
    try {
      const state = await NetInfo.fetch();
      const details = state.details;
      const ip = details && 'ipAddress' in details && typeof details.ipAddress === 'string' ? details.ipAddress : null;
      const subnet = details && 'subnet' in details && typeof details.subnet === 'string' ? details.subnet : null;
      const gateway = details && 'gateway' in details && typeof details.gateway === 'string' ? details.gateway : null;
      const hosts = ip ? subnetHosts(ip, subnet) : [];
      // In Expo Go, hostUri is the PC running Metro; try its WildFly API directly first.
      const metroHost = expoHostIp();
      if (metroHost) {
        for (const context of CONTEXTS) {
          const base = apiUrl(metroHost, 8081, context);
          // Android may take several seconds to establish the first LAN connection
          // after the firewall rule changes; don't mistake that for a dead server.
          const probe = await isRestaurantApi(base, 12_000);
          console.info(`[MF réseau] API via l’hôte Expo (${metroHost}:8081${context}/api/v1): ${probe.reason}`);
          if (probe.ok) {
            await saveServer(base, metroHost);
            return;
          }
          // A timeout means this host could not be reached; different context paths
          // cannot fix that same network timeout.
          if (/cancel|abort|timed out/i.test(probe.reason)) break;
        }
      } else {
        const goHost = Constants.expoGoConfig?.debuggerHost;
        console.warn(`[MF réseau] Adresse Expo LAN absente (${goHost ?? 'debuggerHost absent'}). Lancez Metro avec --lan.`);
      }
      // Android emulator aliases and router gateway are useful fallback candidates.
      if (Platform.OS === 'android') hosts.unshift('10.0.2.2', '10.0.3.2');
      if (gateway && gateway !== ip) hosts.unshift(gateway);
      for (let offset = 0; offset < hosts.length && aliveRef.current && !activeServer.current; offset += 24) {
        const batch = hosts.slice(offset, offset + 24);
        const matches = await Promise.all(batch.flatMap(address => COMMON_PORTS.flatMap(port => CONTEXTS.map(async context => {
          const base = apiUrl(address, port, context);
          const probe = await isRestaurantApi(base);
          return probe.ok ? { base, address } : null;
        }))));
        const match = matches.find(Boolean);
        if (match) {
          await saveServer(match.base, match.address);
          break;
        }
      }
      if (aliveRef.current && !activeServer.current) {
        console.warn('[MF réseau] API introuvable après la recherche locale. Vérifiez le Wi-Fi commun et l’accès pare-feu au port WildFly 8081.');
        setServer({ apiBase: null, phase: 'offline', address: null });
      }
    } finally {
      scanning.current = false;
    }
  }, [saveServer]);

  const resolve = useCallback(async (service: Service) => {
    if (service.txt?.app !== 'maison-fourchette') return;
    const context = service.txt.context || '/Gestion_restaurant';
    for (const ip of service.ipv4 ?? []) {
      if (await verify(apiUrl(ip, service.port, context), ip)) return;
    }
    if (!activeServer.current) void scanLan();
  }, [verify, scanLan]);

  const scan = useCallback(() => {
    const scanner = scannerRef.current;
    void scanLan();
    if (!scanner) return;
    try {
      scanner.stop();
      scanner.scan({ type: 'restaurant', protocol: 'tcp', domain: 'local.', resolveTimeout: 5 });
    } catch {
      // The subnet probe above still runs when Bonjour is unavailable.
    }
  }, [scanLan]);

  useEffect(() => {
    aliveRef.current = true;
    try {
      scannerRef.current = new Zeroconf();
    } catch {
      // Expo Go has no Bonjour native module; probe the current Wi-Fi subnet instead.
      scannerRef.current = null;
    }
    const scanner = scannerRef.current;
    const verifyActive = async () => {
      const current = activeServer.current;
      if (!current) { scan(); return; }
      if (await verify(current.apiBase, current.address)) return;
      if (!aliveRef.current) return;
      activeServer.current = null;
      setServer({ apiBase: null, phase: 'searching', address: null });
      await AsyncStorage.removeItem(STORED_API).catch(() => {});
      scan();
    };
    scanner?.on('resolved', resolve);
    scanner?.on('remove', (name: string) => {
      if (name.startsWith('MaisonFourchette')) void verifyActive();
    });
    scanner?.on('error', () => {
      if (!activeServer.current) void scanLan();
    });
    if (scanner) {
      scanner.checkLocalNetworkAccess({ type: 'restaurant', protocol: 'tcp' })
        .then(access => { if (access !== 'denied') scan(); else void scanLan(); })
        .catch(scan);
    } else {
      void scanLan();
    }

    AsyncStorage.getItem(STORED_API).then(async value => {
      if (!aliveRef.current || !value) return;
      try {
        const saved = JSON.parse(value) as SavedServer;
        if (!(await verify(saved.apiBase, saved.address))) scan();
      } catch { scan(); }
    }).catch(scan);

    const retry = setInterval(() => void verifyActive(), 20_000);
    const unsubscribe = NetInfo.addEventListener(state => {
      const details = state.details;
      const ipAddress = details && 'ipAddress' in details ? details.ipAddress : '';
      const key = `${state.type}:${state.isConnected}:${ipAddress}`;
      if (networkKey.current && key !== networkKey.current) {
        activeServer.current = null;
        setServer({ apiBase: null, phase: 'searching', address: null });
        void AsyncStorage.removeItem(STORED_API).catch(() => {});
        setTimeout(scan, 800);
      }
      networkKey.current = key;
    });
    const appState = AppState.addEventListener('change', next => { if (next === 'active') void verifyActive(); });
    return () => {
      aliveRef.current = false;
      clearInterval(retry);
      unsubscribe();
      appState.remove();
      scanner?.stop();
      scanner?.removeDeviceListeners();
      scannerRef.current = null;
    };
  }, [resolve, scan, scanLan, verify]);

  return server;
}
