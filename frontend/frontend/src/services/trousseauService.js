import api from '../api/axiosConfig';

/**
 * Trousseau Board API service — wraps all /trousseau/** endpoints.
 */
const trousseauService = {
  // ── Board ──────────────────────────────────────────────────────────────────

  createBoard: (data) =>
    api.post('/trousseau/boards', data).then((r) => r.data),

  getMyBoard: () =>
    api.get('/trousseau/boards/mine').then((r) => r.data),

  updateBoard: (boardId, data) =>
    api.put(`/trousseau/boards/${boardId}`, data).then((r) => r.data),

  archiveBoard: (boardId) =>
    api.delete(`/trousseau/boards/${boardId}`).then((r) => r.data),

  // ── Ceremonies ────────────────────────────────────────────────────────────

  addCeremony: (boardId, data) =>
    api.post(`/trousseau/boards/${boardId}/ceremonies`, data).then((r) => r.data),

  removeCeremony: (boardId, ceremonyId) =>
    api.delete(`/trousseau/boards/${boardId}/ceremonies/${ceremonyId}`).then((r) => r.data),

  // ── Items ─────────────────────────────────────────────────────────────────

  addItem: (boardId, ceremonyId, data) =>
    api
      .post(`/trousseau/boards/${boardId}/ceremonies/${ceremonyId}/items`, data)
      .then((r) => r.data),

  removeItem: (boardId, ceremonyId, itemId) =>
    api
      .delete(`/trousseau/boards/${boardId}/ceremonies/${ceremonyId}/items/${itemId}`)
      .then((r) => r.data),

  // ── Collaborators ─────────────────────────────────────────────────────────

  addCollaborator: (boardId, data) =>
    api.post(`/trousseau/boards/${boardId}/collaborators`, data).then((r) => r.data),

  revokeCollaborator: (boardId, collaboratorId) =>
    api
      .delete(`/trousseau/boards/${boardId}/collaborators/${collaboratorId}`)
      .then((r) => r.data),

  // ── Public Share & Voting ─────────────────────────────────────────────────

  getSharedView: (token) =>
    api.get(`/trousseau/share/${token}`).then((r) => r.data),

  castVote: (token, itemId, data) =>
    api.post(`/trousseau/share/${token}/vote/${itemId}`, data).then((r) => r.data),

  // ── Cart Conversion ───────────────────────────────────────────────────────

  convertToCart: (boardId, ceremonyId, data) =>
    api
      .post(`/trousseau/boards/${boardId}/ceremonies/${ceremonyId}/cart`, data)
      .then((r) => r.data),
};

export default trousseauService;
