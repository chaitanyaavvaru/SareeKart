import { useEffect, useState, useMemo, useRef } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Loader2, CheckCircle2 } from 'lucide-react';
import {
  fetchMyBoard,
  createBoard,
  updateBoard,
  archiveBoard,
  addCeremony,
  removeCeremony,
  addItem,
  removeItem,
  addCollaborator,
  revokeCollaborator,
  convertToCart,
  setActiveCeremony,
  setSseConnected,
  applyLiveEvent,
  clearConversionResult,
} from '../../redux/slices/trousseauSlice';

import BoardHeader from './components/BoardHeader';
import CeremonyTabs from './components/CeremonyTabs';
import CeremonyPanel from './components/CeremonyPanel';
import EmptyStudioState from './components/EmptyStudioState';
import AddCeremonyModal from './components/AddCeremonyModal';
import AddItemModal from './components/AddItemModal';
import CollaboratorsDrawer from './components/CollaboratorsDrawer';

export default function TrousseauStudioPage() {
  const dispatch = useDispatch();
  const {
    board,
    activeCeremonyId,
    loading,
    initialized,
    actionLoading,
    sseConnected,
    conversionResult,
  } = useSelector((state) => state.trousseau);

  // Modals & Drawers state
  const [isAddCeremonyOpen, setIsAddCeremonyOpen] = useState(false);
  const [isAddItemOpen, setIsAddItemOpen] = useState(false);
  const [isCollaboratorsOpen, setIsCollaboratorsOpen] = useState(false);
  const [isEditModalOpen, setIsEditModalOpen] = useState(false);

  // Edit Board Form State
  const [editTitle, setEditTitle] = useState('');
  const [editDate, setEditDate] = useState('');
  const [editBudget, setEditBudget] = useState('');

  // Guard initial fetch against StrictMode double-invocation and premature empty-state flash
  const hasFetchedRef = useRef(false);
  useEffect(() => {
    if (hasFetchedRef.current) return;
    hasFetchedRef.current = true;
    dispatch(fetchMyBoard());
  }, [dispatch]);

  const handleOpenEditModal = () => {
    if (board) {
      setEditTitle(board.title || '');
      setEditDate(board.weddingDate || '');
      setEditBudget(board.budgetLimit || '');
    }
    setIsEditModalOpen(true);
  };

  // ── SSE Live Updates Subscription ──────────────────────────────────────────
  useEffect(() => {
    if (!board?.id) return;

    const token = localStorage.getItem('sareekart_token');
    if (!token) return;

    const controller = new AbortController();
    let reconnectTimer = null;

    const handleSseEvent = (type, rawData) => {
      if (type === 'CONNECTED') {
        dispatch(setSseConnected(true));
        return;
      }
      if (!rawData) return;
      try {
        const data = JSON.parse(rawData);
        dispatch(applyLiveEvent({ type, data }));
      } catch (e) {
        console.error(`Failed to parse SSE event: ${type}`, e);
      }
    };

    const connectSse = async () => {
      try {
        const response = await fetch(`/api/trousseau/boards/${board.id}/stream`, {
          method: 'GET',
          headers: {
            Authorization: `Bearer ${token}`,
            Accept: 'text/event-stream',
          },
          signal: controller.signal,
        });

        if (!response.ok || !response.body) {
          dispatch(setSseConnected(false));
          return;
        }

        const reader = response.body.getReader();
        const decoder = new TextDecoder('utf-8');
        let buffer = '';

        while (!controller.signal.aborted) {
          const { value, done } = await reader.read();
          if (done) break;

          buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n');

          let boundaryIdx = buffer.indexOf('\n\n');
          while (boundaryIdx !== -1) {
            const rawFrame = buffer.slice(0, boundaryIdx);
            buffer = buffer.slice(boundaryIdx + 2);

            if (rawFrame.trim()) {
              let eventType = 'message';
              const dataLines = [];
              for (const line of rawFrame.split('\n')) {
                if (line.startsWith('event:')) {
                  eventType = line.slice(6).replace(/^ /, '').trim() || 'message';
                } else if (line.startsWith('data:')) {
                  dataLines.push(line.slice(5).replace(/^ /, ''));
                }
              }
              handleSseEvent(eventType, dataLines.join('\n'));
            }

            boundaryIdx = buffer.indexOf('\n\n');
          }
        }
      } catch (err) {
        if (controller.signal.aborted || err?.name === 'AbortError') {
          return;
        }
        console.warn('SSE subscription interrupted:', err);
      } finally {
        if (!controller.signal.aborted) {
          dispatch(setSseConnected(false));
          reconnectTimer = setTimeout(connectSse, 3000);
        }
      }
    };

    connectSse();

    return () => {
      if (reconnectTimer) clearTimeout(reconnectTimer);
      controller.abort();
      dispatch(setSseConnected(false));
    };
  }, [board?.id, dispatch]);

  // Active ceremony lookup
  const activeCeremony = useMemo(() => {
    if (!board || !board.ceremonies) return null;
    return board.ceremonies.find((c) => c.id === activeCeremonyId) || board.ceremonies[0] || null;
  }, [board, activeCeremonyId]);

  // Product IDs already added to the active ceremony (for duplicate check UI)
  const existingProductIds = useMemo(() => {
    if (!activeCeremony || !activeCeremony.items) return [];
    return activeCeremony.items.map((i) => i.productId);
  }, [activeCeremony]);

  // Handlers
  const handleCreateBoard = async (boardData) => {
    const res = await dispatch(createBoard(boardData)).unwrap();
    // Pre-populate with a standard wedding ceremony
    if (res?.id) {
      await dispatch(
        addCeremony({
          boardId: res.id,
          data: {
            name: 'Wedding Day (Muhurtham)',
            ceremonyType: 'WEDDING',
            notes: 'Main wedding ritual sarees',
          },
        })
      ).unwrap();
    }
  };

  const handleUpdateBoard = async (e) => {
    e.preventDefault();
    if (!board?.id) return;
    await dispatch(
      updateBoard({
        boardId: board.id,
        data: {
          title: editTitle,
          weddingDate: editDate || null,
          budgetLimit: editBudget ? Number(editBudget) : null,
        },
      })
    ).unwrap();
    setIsEditModalOpen(false);
  };

  const handleArchiveBoard = async () => {
    if (!board?.id) return;
    await dispatch(archiveBoard(board.id)).unwrap();
  };

  const handleAddCeremony = async (data) => {
    if (!board?.id) return;
    await dispatch(addCeremony({ boardId: board.id, data })).unwrap();
  };

  const handleRemoveCeremony = async (ceremonyId) => {
    if (!board?.id) return;
    await dispatch(removeCeremony({ boardId: board.id, ceremonyId })).unwrap();
  };

  const handleAddItem = async (data) => {
    if (!board?.id || !activeCeremony?.id) return;
    await dispatch(addItem({ boardId: board.id, ceremonyId: activeCeremony.id, data })).unwrap();
  };

  const handleRemoveItem = async (itemId) => {
    if (!board?.id || !activeCeremony?.id) return;
    await dispatch(removeItem({ boardId: board.id, ceremonyId: activeCeremony.id, itemId })).unwrap();
  };

  const handleAddCollaborator = async (data) => {
    if (!board?.id) return;
    await dispatch(addCollaborator({ boardId: board.id, data })).unwrap();
  };

  const handleRevokeCollaborator = async (collaboratorId) => {
    if (!board?.id) return;
    await dispatch(revokeCollaborator({ boardId: board.id, collaboratorId })).unwrap();
  };

  const handleConvertToCart = async (ceremonyId, itemIds) => {
    if (!board?.id) return;
    await dispatch(convertToCart({ boardId: board.id, ceremonyId, data: { itemIds } })).unwrap();
  };

  if (loading || (!initialized && !board)) {
    return (
      <div className="min-h-[70vh] flex flex-col items-center justify-center gap-3 text-text-muted">
        <Loader2 className="w-8 h-8 animate-spin text-[#C89B3C]" />
        <span className="font-serif text-sm tracking-wider uppercase">Loading Bridal Studio...</span>
      </div>
    );
  }

  // If no active board, show empty state
  if (!board) {
    return <EmptyStudioState onCreateBoard={handleCreateBoard} loading={actionLoading} />;
  }

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-8">
      {/* 1-Click Cart Conversion Success/Feedback Banner */}
      {conversionResult && (
        <div className="bg-emerald-50 border border-emerald-200 p-4 rounded-2xl flex items-start justify-between gap-3 animate-in fade-in duration-200">
          <div className="flex items-center gap-3">
            <CheckCircle2 className="w-5 h-5 text-emerald-600 shrink-0" />
            <div className="text-xs">
              <p className="font-bold text-emerald-900">
                {conversionResult.convertedCount} {conversionResult.convertedCount === 1 ? 'saree' : 'sarees'} successfully converted into your cart!
              </p>
              {conversionResult.skippedCount > 0 && (
                <p className="text-amber-800 mt-1">
                  Note: {conversionResult.skippedCount} items were skipped ({conversionResult.skippedReasons?.join(', ')}).
                </p>
              )}
            </div>
          </div>
          <button
            type="button"
            onClick={() => dispatch(clearConversionResult())}
            className="text-emerald-700 hover:text-emerald-900 text-xs font-semibold"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Board Header Overview */}
      <BoardHeader
        board={board}
        sseConnected={sseConnected}
        onOpenCollaborators={() => setIsCollaboratorsOpen(true)}
        onArchiveBoard={handleArchiveBoard}
        onOpenEditModal={handleOpenEditModal}
        isOwner={true}
      />

      {/* Ceremony Navigation Tabs */}
      <CeremonyTabs
        ceremonies={board.ceremonies || []}
        activeCeremonyId={activeCeremony?.id}
        onSelectCeremony={(id) => dispatch(setActiveCeremony(id))}
        onOpenAddCeremony={() => setIsAddCeremonyOpen(true)}
        onRemoveCeremony={handleRemoveCeremony}
        isOwner={true}
      />

      {/* Ceremony Panel with Grid of Sarees */}
      <CeremonyPanel
        ceremony={activeCeremony}
        onOpenAddItem={() => setIsAddItemOpen(true)}
        onRemoveItem={handleRemoveItem}
        onConvertToCart={handleConvertToCart}
        isOwner={true}
        actionLoading={actionLoading}
      />

      {/* Add Ceremony Modal */}
      <AddCeremonyModal
        isOpen={isAddCeremonyOpen}
        onClose={() => setIsAddCeremonyOpen(false)}
        onAddCeremony={handleAddCeremony}
      />

      {/* Add Saree Item Modal */}
      <AddItemModal
        isOpen={isAddItemOpen}
        onClose={() => setIsAddItemOpen(false)}
        ceremonyName={activeCeremony?.name || 'Ceremony'}
        onAddItem={handleAddItem}
        existingProductIds={existingProductIds}
      />

      {/* Collaborators & WhatsApp Sharing Drawer */}
      <CollaboratorsDrawer
        isOpen={isCollaboratorsOpen}
        onClose={() => setIsCollaboratorsOpen(false)}
        collaborators={board.collaborators || []}
        onAddCollaborator={handleAddCollaborator}
        onRevokeCollaborator={handleRevokeCollaborator}
        boardTitle={board.title}
      />

      {/* Edit Board Metadata Modal */}
      {isEditModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs">
          <div className="bg-white rounded-3xl max-w-md w-full shadow-2xl border border-[#E6DFD3] p-6 space-y-4">
            <h3 className="font-serif text-lg font-bold text-[#2B0F1E]">Edit Trousseau Details</h3>
            <form onSubmit={handleUpdateBoard} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-[#22181C] mb-1">Title</label>
                <input
                  type="text"
                  required
                  value={editTitle}
                  onChange={(e) => setEditTitle(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl border border-[#E6DFD3] text-xs font-medium outline-none focus:border-[#C89B3C]"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-[#22181C] mb-1">Wedding Date</label>
                <input
                  type="date"
                  value={editDate}
                  onChange={(e) => setEditDate(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl border border-[#E6DFD3] text-xs font-medium outline-none focus:border-[#C89B3C]"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-[#22181C] mb-1">Budget Limit (₹)</label>
                <input
                  type="number"
                  value={editBudget}
                  onChange={(e) => setEditBudget(e.target.value)}
                  className="w-full px-3.5 py-2 rounded-xl border border-[#E6DFD3] text-xs font-medium outline-none focus:border-[#C89B3C]"
                />
              </div>
              <div className="pt-2 flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsEditModalOpen(false)}
                  className="px-4 py-2 text-xs font-semibold text-gray-600 hover:text-gray-900"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-5 py-2 rounded-xl text-xs font-bold uppercase tracking-wider bg-[#2B0F1E] text-white hover:bg-[#3D142A]"
                >
                  Save Changes
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
