import type {
  Alerta,
  NovaTransacao,
  Pagina,
  StatusTransacao,
  TransacaoCriada,
  UsuarioExtrato,
} from "./types";

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...init?.headers,
    },
  });

  if (!response.ok) {
    const body = await response.text();
    let message = `Falha HTTP ${response.status}`;
    if (body) {
      try {
        const parsed: { message?: string; detail?: string } = JSON.parse(body);
        message = parsed.message ?? parsed.detail ?? message;
      } catch {
        message = `${message}: ${body}`;
      }
    }
    throw new Error(message);
  }
  return response.json() as Promise<T>;
}

export function registrarTransacao(
  payload: NovaTransacao,
  idempotencyKey: string,
): Promise<TransacaoCriada> {

  console.log('registrarTransacao ------------------------------');
  console.log(payload);

  return request("/api/v1/transacoes", {
    method: "POST",
    headers: {
      "Idempotency-Key": idempotencyKey,
      "X-Correlation-ID": crypto.randomUUID(),
    },
    body: JSON.stringify(payload),
  });
}

export function consultarUsuario(usuarioId: string): Promise<UsuarioExtrato> {
  return request(`/api/v1/consultas/usuarios/${encodeURIComponent(usuarioId)}`);
}

export function consultarAlertas(page = 0): Promise<Pagina<Alerta>> {
  return request(`/api/v1/consultas/alertas?page=${page}&size=10`);
}

export function alterarStatus(
  id: string,
  status: StatusTransacao,
): Promise<TransacaoCriada> {
  return request(`/api/v1/transacoes/${encodeURIComponent(id)}/status`, {
    method: "PUT",
    headers: { "X-Correlation-ID": crypto.randomUUID() },
    body: JSON.stringify({ status, motivo: "Ação iniciada pelo painel antifraude" }),
  });
}

export function consultarAlerta(id: string): Promise<Alerta> {
  return request(`/api/v1/consultas/alertas/${encodeURIComponent(id)}`);
}
