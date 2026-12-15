// EnterpriseQuickMenu.tsx
// Menu rápido do botão "Empreendimentos" do header (botão direito): até 5 obras não
// arquivadas à esquerda; ao passar o rato numa, à direita o estado, o local e as ações
// (orçamento, faturas, classificar, detalhes, exportar). Variante "B — painel dividido"
// escolhida a 2026-12-09. Fecho (clique fora / Escape) igual ao `EnterpriseContextMenu`.

import React, { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Spin } from 'antd';
import {
  EyeOutlined,
  FileTextOutlined,
  FileDoneOutlined,
  TagOutlined,
  DownloadOutlined,
  EnvironmentOutlined,
} from '@ant-design/icons';
import {
  getCachedQuickMenuEnterprises,
  refreshQuickMenuEnterprises,
  type QuickMenuEnterprise,
} from '@/services/enterpriseService';
import EnterpriseViewDrawer from '@/components/enterprise/EnterpriseViewDrawer';
import { BudgetExportModal } from '@/components/budget/BudgetExportModal';

const STATUS_LABEL: Record<string, string> = {
  planning: 'Planeamento',
  under_construction: 'Em construção',
  active: 'Ativo',
  completed: 'Concluído',
  suspended: 'Suspenso',
  cancelled: 'Cancelado',
};

const STATUS_DOT: Record<string, string> = {
  under_construction: 'var(--ind-accent-600)',
  active: 'var(--ind-accent-600)',
  planning: 'var(--ind-neutral-500)',
  completed: 'var(--ind-neutral-700)',
};

interface Props {
  /** Canto superior esquerdo do painel (por baixo do botão do header). */
  anchor: { x: number; y: number } | null;
  onClose: () => void;
  /** Classificar faturas escreve dados — só o ADMIN o vê. */
  canClassify: boolean;
}

const EnterpriseQuickMenu: React.FC<Props> = ({ anchor, onClose, canClassify }) => {
  const navigate = useNavigate();
  const panelRef = useRef<HTMLDivElement>(null);
  const [items, setItems] = useState<QuickMenuEnterprise[] | null>(null);
  const [error, setError] = useState(false);
  const [hovered, setHovered] = useState(0);
  const [detailsId, setDetailsId] = useState<string | null>(null);
  const [exportId, setExportId] = useState<string | null>(null);
  const visible = anchor !== null;

  // Abre logo com a lista guardada (o AppLayout pede-a ao carregar) e atualiza-a em
  // segundo plano — o estado de uma obra muda noutras páginas. Só mostra o spinner se
  // ainda não houver nenhuma, e só mostra erro se não houver nada para mostrar.
  useEffect(() => {
    if (!visible) return;
    let cancelled = false;
    const cached = getCachedQuickMenuEnterprises();
    setItems(cached);
    setError(false);
    setHovered(0);
    refreshQuickMenuEnterprises()
      .then((list) => { if (!cancelled) setItems(list); })
      .catch(() => { if (!cancelled && !cached) setError(true); });
    return () => { cancelled = true; };
  }, [visible]);

  // Fechar ao clicar fora, botão direito noutro sítio, ou Escape.
  useEffect(() => {
    if (!visible) return;
    const close = () => onClose();
    const esc = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    const timer = setTimeout(() => {
      document.addEventListener('click', close);
      document.addEventListener('contextmenu', close);
      document.addEventListener('keydown', esc);
    }, 0);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('click', close);
      document.removeEventListener('contextmenu', close);
      document.removeEventListener('keydown', esc);
    };
  }, [visible, onClose]);

  // Não deixar o painel sair do ecrã pela direita.
  useEffect(() => {
    if (visible && panelRef.current && anchor) {
      const rect = panelRef.current.getBoundingClientRect();
      if (rect.right > window.innerWidth - 8) {
        panelRef.current.style.left = `${Math.max(8, window.innerWidth - rect.width - 8)}px`;
      }
    }
  }, [visible, anchor, items]);

  const current = items && items.length > 0 ? items[Math.min(hovered, items.length - 1)] : null;
  const go = (path: string) => { onClose(); navigate(path); };
  const base = '/backoffice/empreendimentos';

  const actionStyle: React.CSSProperties = {
    display: 'flex', flexDirection: 'column', alignItems: 'flex-start', gap: 4,
    padding: 12, minHeight: 64, border: '1px solid var(--ind-neutral-300)', borderRadius: 8,
    background: '#fff', cursor: 'pointer', textAlign: 'left', fontFamily: 'inherit',
    fontSize: 14, fontWeight: 600, color: 'var(--ind-color-text)',
  };
  const iconStyle: React.CSSProperties = { fontSize: 18, color: 'var(--ind-accent-700)' };

  return (
    <>
      {visible && anchor && (
        <div
          ref={panelRef}
          role="menu"
          aria-label="Empreendimentos recentes"
          onClick={(e) => e.stopPropagation()}
          onContextMenu={(e) => { e.preventDefault(); e.stopPropagation(); }}
          style={{
            position: 'fixed', top: anchor.y, left: anchor.x, zIndex: 9999,
            width: 560, maxWidth: 'calc(100vw - 16px)', display: 'flex', flexWrap: 'wrap',
            background: '#fff', border: '1px solid var(--ind-neutral-200)', borderRadius: 12,
            boxShadow: 'var(--ind-shadow-lg)', overflow: 'hidden',
            animation: 'ctxFadeIn 0.12s ease-out',
          }}
        >
          {/* Coluna esquerda: as obras */}
          <div style={{ flex: '1 1 250px', padding: 6, borderRight: '1px solid var(--ind-neutral-200)', display: 'flex', flexDirection: 'column' }}>
            <div style={{ padding: '8px 10px 6px', fontSize: 13, color: 'var(--ind-neutral-700)' }}>
              Obras alteradas recentemente
            </div>
            {items === null && !error && (
              <div style={{ padding: 24, textAlign: 'center' }}><Spin size="small" /></div>
            )}
            {error && (
              <div style={{ padding: '10px', fontSize: 13, color: 'var(--ind-neutral-700)' }}>
                Não foi possível carregar as obras.
              </div>
            )}
            {items && items.length === 0 && (
              <div style={{ padding: '10px', fontSize: 13, color: 'var(--ind-neutral-700)' }}>
                Não há obras por arquivar.
              </div>
            )}
            {items?.map((e, i) => {
              const active = current?.id === e.id;
              return (
                <button
                  key={e.id}
                  type="button"
                  role="menuitem"
                  onMouseEnter={() => setHovered(i)}
                  onFocus={() => setHovered(i)}
                  onClick={() => go(`${base}/${e.id}/budget`)}
                  title="Abrir orçamento"
                  style={{
                    display: 'flex', alignItems: 'center', gap: 10, width: '100%', minHeight: 44,
                    padding: '9px 10px', border: 'none', borderRadius: 6, cursor: 'pointer',
                    textAlign: 'left', fontFamily: 'inherit', fontSize: 14, fontWeight: 600,
                    background: active ? 'var(--ind-accent-800)' : 'transparent',
                    color: active ? '#fff' : 'var(--ind-color-text)',
                  }}
                >
                  <span style={{ width: 8, height: 8, borderRadius: '50%', flex: 'none', background: STATUS_DOT[e.status] ?? 'var(--ind-neutral-400)' }} />
                  <span style={{ flex: 1, minWidth: 0, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                    {e.name}
                  </span>
                </button>
              );
            })}
            <button
              type="button"
              onClick={() => go(base)}
              style={{
                marginTop: 'auto', padding: 10, border: 'none', borderTop: '1px solid var(--ind-neutral-200)',
                background: 'transparent', textAlign: 'left', cursor: 'pointer', fontFamily: 'inherit',
                fontSize: 14, fontWeight: 600, color: 'var(--ind-accent-700)',
              }}
            >
              Ver todos →
            </button>
          </div>

          {/* Coluna direita: a obra apontada e as ações */}
          {current && (
            <div style={{ flex: '1 1 270px', padding: 16, display: 'flex', flexDirection: 'column', gap: 12, background: 'var(--ind-neutral-100)' }}>
              <div>
                <div style={{ fontFamily: 'var(--ind-font-heading)', fontWeight: 700, fontSize: 22, lineHeight: 1.1, overflowWrap: 'anywhere' }}>
                  {current.name}
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, alignItems: 'center', marginTop: 6, fontSize: 13, color: 'var(--ind-neutral-700)' }}>
                  <span className="ind-tag ind-tag-accent">{STATUS_LABEL[current.status] ?? current.status}</span>
                  {current.city && <span><EnvironmentOutlined /> {current.city}</span>}
                </div>
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: 8 }}>
                <button type="button" style={actionStyle} onClick={() => go(`${base}/${current.id}/budget`)}>
                  <FileTextOutlined style={iconStyle} />Orçamento
                </button>
                <button type="button" style={actionStyle} onClick={() => go(`${base}/${current.id}/invoices`)}>
                  <FileDoneOutlined style={iconStyle} />Faturas
                </button>
                {canClassify && (
                  <button type="button" style={actionStyle} onClick={() => go(`${base}/${current.id}/classify`)}>
                    <TagOutlined style={iconStyle} />Classificar faturas
                  </button>
                )}
                <button type="button" style={actionStyle} onClick={() => { onClose(); setDetailsId(current.id); }}>
                  <EyeOutlined style={iconStyle} />Ver detalhes
                </button>
              </div>
              <button
                type="button"
                onClick={() => { onClose(); setExportId(current.id); }}
                style={{
                  display: 'flex', alignItems: 'center', gap: 8, padding: '8px 2px', border: 'none',
                  background: 'transparent', cursor: 'pointer', fontFamily: 'inherit',
                  fontSize: 14, fontWeight: 600, color: 'var(--ind-accent-700)',
                }}
              >
                <DownloadOutlined />Exportar pasta da obra
              </button>
            </div>
          )}
        </div>
      )}

      <EnterpriseViewDrawer
        open={detailsId !== null}
        enterpriseId={detailsId ?? undefined}
        onClose={() => setDetailsId(null)}
      />
      {exportId && (
        <BudgetExportModal open enterpriseId={exportId} onClose={() => setExportId(null)} />
      )}
    </>
  );
};

export default EnterpriseQuickMenu;
