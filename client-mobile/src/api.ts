export type MenuItem = {
  id: number;
  name: string;
  category: string;
  description: string;
  price: number;
  currency: 'MGA';
  image: string;
  imageUrl: string;
};

export type DiningTable = { id: number; number: number; capacity: number };
export type CartLine = { item: MenuItem; quantity: number };
export type TrackedOrder = {
  orderId: number;
  trackingCode: string;
  status: string;
  total: number;
  currency: 'MGA';
};
export type TrackedReservation = { reservationId: number; trackingCode: string; status: string };
export type CustomerProfile = { id: number; firstName: string; lastName: string; name: string; email: string; phone: string };
export type CustomerSession = { token: string; profile: CustomerProfile };

export class ApiError extends Error {
  constructor(message: string, readonly status: number, readonly code?: string) { super(message); }
}

export async function api<T>(base: string, path: string, init: RequestInit = {}): Promise<T> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 12_000);
  try {
    const response = await fetch(`${base}${path}`, {
      ...init,
      signal: controller.signal,
      headers: { Accept: 'application/json', ...(init.body ? { 'Content-Type': 'application/json' } : {}), ...init.headers },
    });
    const payload = await response.json();
    if (!response.ok) {
      throw new ApiError(payload?.error?.message ?? `Erreur serveur (${response.status}).`, response.status, payload?.error?.code);
    }
    return payload as T;
  } finally {
    clearTimeout(timer);
  }
}

export const money = (value: number) => `${Math.round(value).toLocaleString('fr-FR')} MGA`;
export const today = () => {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
};
export const currentTime = () => {
  const now = new Date();
  return `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
};
