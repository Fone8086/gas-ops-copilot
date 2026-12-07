(() => {
    const state = {
        sessions: [
            { id: 'desk-1', name: '营业厅工位 #1', messages: [] },
            { id: 'desk-2', name: '营业厅工位 #2', messages: [] }
        ],
        activeSessionId: 'desk-1',
        streaming: false,
        eventSource: null
    };

    const els = {
        appShell: document.querySelector('.app-shell'),
        sessionList: document.getElementById('sessionList'),
        newSessionBtn: document.getElementById('newSessionBtn'),
        currentSessionTitle: document.getElementById('currentSessionTitle'),
        clearMemoryBtn: document.getElementById('clearMemoryBtn'),
        toggleInspectorBtn: document.getElementById('toggleInspectorBtn'),
        refreshInspectorBtn: document.getElementById('refreshInspectorBtn'),
        welcomeState: document.getElementById('welcomeState'),
        messageList: document.getElementById('messageList'),
        chatContainer: document.getElementById('chatContainer'),
        quickFollowups: document.getElementById('quickFollowups'),
        chatForm: document.getElementById('chatForm'),
        messageInput: document.getElementById('messageInput'),
        sendBtn: document.getElementById('sendBtn'),
        memoryCountText: document.getElementById('memoryCountText'),
        memoryMeterFill: document.getElementById('memoryMeterFill'),
        inspectorSessionId: document.getElementById('inspectorSessionId'),
        memoryTimeline: document.getElementById('memoryTimeline')
    };

    function getActiveSession() {
        return state.sessions.find(s => s.id === state.activeSessionId);
    }

    function escapeHtml(str) {
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    /** Lightweight offline Markdown renderer (supports tables, lists, headings, bold, inline code) */
    function renderMarkdown(raw) {
        const escaped = escapeHtml(raw || '');
        const lines = escaped.split('\n');
        let html = '';
        let inUl = false;
        let inOl = false;

        const formatInline = (text) => text
            .replace(/\\\*/g, '&#42;')
            .replace(/`([^`]+)`/g, '<code>$1</code>')
            .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
            .replace(/&#42;/g, '*');

        const closeLists = () => {
            if (inUl) { html += '</ul>'; inUl = false; }
            if (inOl) { html += '</ol>'; inOl = false; }
        };

        const isTableLine = (line) => /^\|.+\|$/.test(line);
        const isSeparatorLine = (line) => /^\|[\s:-]+(\|[\s:-]+)+\|?$/.test(line);
        const parseTableCells = (line) => line
            .replace(/^\|/, '')
            .replace(/\|$/, '')
            .split('|')
            .map(c => c.trim());

        for (let i = 0; i < lines.length; i++) {
            const trimmed = lines[i].trim();
            if (!trimmed) {
                closeLists();
                continue;
            }

            // Markdown table block
            if (isTableLine(trimmed) && i + 1 < lines.length && isSeparatorLine(lines[i + 1].trim())) {
                closeLists();
                const headers = parseTableCells(trimmed);
                i += 2; // skip header & separator
                const rows = [];
                while (i < lines.length && isTableLine(lines[i].trim())) {
                    rows.push(parseTableCells(lines[i].trim()));
                    i++;
                }
                i--; // compensate outer loop increment

                html += '<div class="md-table-wrap"><table class="md-table"><thead><tr>';
                for (const h of headers) {
                    html += `<th>${formatInline(h)}</th>`;
                }
                html += '</tr></thead><tbody>';
                for (const row of rows) {
                    html += '<tr>';
                    for (let c = 0; c < headers.length; c++) {
                        html += `<td>${formatInline(row[c] || '')}</td>`;
                    }
                    html += '</tr>';
                }
                html += '</tbody></table></div>';
                continue;
            }

            if (/^###\s*/.test(trimmed)) {
                closeLists();
                html += `<h4>${formatInline(trimmed.replace(/^###\s*/, ''))}</h4>`;
            } else if (/^##\s*/.test(trimmed)) {
                closeLists();
                html += `<h3>${formatInline(trimmed.replace(/^##\s*/, ''))}</h3>`;
            } else if (/^#\s+/.test(trimmed)) {
                closeLists();
                html += `<h3>${formatInline(trimmed.replace(/^#\s+/, ''))}</h3>`;
            } else if (/^&gt;\s?/.test(trimmed)) {
                closeLists();
                html += `<blockquote class="md-quote">${formatInline(trimmed.replace(/^&gt;\s?/, ''))}</blockquote>`;
            } else if (/^[-*]\s+/.test(trimmed) || /^-[^\s-]/.test(trimmed)) {
                if (inOl) { html += '</ol>'; inOl = false; }
                if (!inUl) { html += '<ul>'; inUl = true; }
                html += `<li>${formatInline(trimmed.replace(/^[-*]\s*/, ''))}</li>`;
            } else if (/^\d+\.\s*/.test(trimmed)) {
                if (inUl) { html += '</ul>'; inUl = false; }
                if (!inOl) { html += '<ol>'; inOl = true; }
                html += `<li>${formatInline(trimmed.replace(/^\d+\.\s*/, ''))}</li>`;
            } else {
                closeLists();
                html += `<p>${formatInline(trimmed)}</p>`;
            }
        }
        closeLists();
        return html || '<p></p>';
    }

    function renderSessions() {
        els.sessionList.innerHTML = '';
        for (const session of state.sessions) {
            const li = document.createElement('li');
            li.className = `session-item ${session.id === state.activeSessionId ? 'active' : ''}`;
            li.innerHTML = `
                <div class="session-item-meta">
                    <span class="session-item-name">${escapeHtml(session.name)}</span>
                    <span class="session-item-id">${escapeHtml(session.id)}</span>
                </div>
                ${state.sessions.length > 1 ? '<button class="session-delete" type="button" title="删除会话">&times;</button>' : ''}
            `;
            li.addEventListener('click', (e) => {
                if (e.target.closest('.session-delete')) {
                    deleteSession(session.id);
                    return;
                }
                switchSession(session.id);
            });
            els.sessionList.appendChild(li);
        }
    }

    function renderMessages() {
        const session = getActiveSession();
        els.currentSessionTitle.textContent = session.name;
        els.inspectorSessionId.textContent = session.id;

        const hasMessages = session.messages.length > 0;
        els.welcomeState.classList.toggle('hidden', hasMessages);
        els.messageList.classList.toggle('hidden', !hasMessages);
        els.quickFollowups.classList.toggle('hidden', !hasMessages);

        els.messageList.innerHTML = '';
        for (const msg of session.messages) {
            els.messageList.appendChild(buildMessageElement(msg));
        }
        scrollToBottom();
    }

    function buildMessageElement(msg) {
        const row = document.createElement('div');
        row.className = `msg-row ${msg.role}`;

        if (msg.role === 'assistant') {
            const avatar = document.createElement('div');
            avatar.className = 'msg-avatar';
            avatar.textContent = 'AI';
            row.appendChild(avatar);
        }

        const bubble = document.createElement('div');
        bubble.className = `msg-bubble ${msg.error ? 'error-bubble' : ''}`;

        if (msg.role === 'assistant' && msg.tools && msg.tools.length > 0) {
            const badges = document.createElement('div');
            badges.className = 'tool-badges';
            for (const tool of msg.tools) {
                const span = document.createElement('span');
                span.className = 'tool-badge';
                span.textContent = `⚡ ${tool}`;
                badges.appendChild(span);
            }
            bubble.appendChild(badges);
        }

        const body = document.createElement('div');
        body.className = 'msg-body';
        if (msg.role === 'user') {
            body.textContent = msg.content;
        } else {
            body.innerHTML = renderMarkdown(msg.content) + (msg.streaming ? '<span class="streaming-cursor"></span>' : '');
        }
        bubble.appendChild(body);
        row.appendChild(bubble);
        return row;
    }

    function scrollToBottom() {
        els.chatContainer.scrollTop = els.chatContainer.scrollHeight;
    }

    async function fetchMemorySnapshot(sessionId) {
        try {
            const res = await fetch(`/api/assistant/sessions/${encodeURIComponent(sessionId)}/memory`);
            if (!res.ok) return null;
            const data = await res.json();
            renderInspector(data);
            return data;
        } catch {
            return null;
        }
    }

    function renderInspector(snapshot) {
        if (!snapshot) return;
        const pct = Math.min(100, Math.round((snapshot.currentCount / snapshot.maxMessages) * 100));
        els.memoryCountText.textContent = `${snapshot.currentCount} / ${snapshot.maxMessages}`;
        els.memoryMeterFill.style.width = `${pct}%`;
        els.inspectorSessionId.textContent = snapshot.sessionId;

        if (!snapshot.messages || snapshot.messages.length === 0) {
            els.memoryTimeline.innerHTML = '<div class="inspector-empty">当前会话尚无服务端记忆。发送消息后，此处将实时展示 System Prompt、工具调用与多轮上下文窗口。</div>';
            return;
        }

        els.memoryTimeline.innerHTML = '';
        for (const entry of snapshot.messages) {
            const card = document.createElement('div');
            card.className = 'mem-card';
            const roleLabel = entry.role.replace('_', ' ');
            card.innerHTML = `
                <div class="mem-card-head">
                    <span class="mem-role mem-role-${escapeHtml(entry.role)}">${escapeHtml(roleLabel)}</span>
                    ${entry.toolName ? `<span class="mem-tool-name">${escapeHtml(entry.toolName)}</span>` : ''}
                </div>
                <div class="mem-content">${escapeHtml(entry.content)}</div>
            `;
            els.memoryTimeline.appendChild(card);
        }
        els.memoryTimeline.scrollTop = els.memoryTimeline.scrollHeight;
    }

    /** Extract tool names invoked during the most recent turn from ChatMemory snapshot */
    function extractLatestTurnTools(snapshot) {
        if (!snapshot || !snapshot.messages) return [];
        const msgs = snapshot.messages;
        const tools = [];
        for (let i = msgs.length - 1; i >= 0; i--) {
            if (msgs[i].role === 'user') break;
            if (msgs[i].role === 'tool_call' && msgs[i].toolName) {
                tools.unshift(msgs[i].toolName);
            }
        }
        return [...new Set(tools)];
    }

    function sendMessage(text) {
        const trimmed = (text || '').trim();
        if (!trimmed || state.streaming) return;

        const session = getActiveSession();
        session.messages.push({ role: 'user', content: trimmed });

        const assistantMsg = { role: 'assistant', content: '', streaming: true, tools: [], error: false };
        session.messages.push(assistantMsg);

        state.streaming = true;
        els.sendBtn.disabled = true;
        els.messageInput.value = '';
        autoResizeTextarea();
        renderMessages();

        const msgNodes = els.messageList.querySelectorAll('.msg-row.assistant .msg-body');
        const activeBody = msgNodes[msgNodes.length - 1];

        const url = `/api/assistant/stream?sessionId=${encodeURIComponent(session.id)}&message=${encodeURIComponent(trimmed)}`;
        const es = new EventSource(url);
        state.eventSource = es;

        const finish = async (isError = false, errorText = '') => {
            if (!state.streaming) return;
            es.close();
            state.eventSource = null;
            state.streaming = false;
            els.sendBtn.disabled = false;
            assistantMsg.streaming = false;
            if (isError) {
                assistantMsg.error = true;
                assistantMsg.content = errorText || '连接中断或服务暂时繁忙，请稍后重试。';
            }
            const snapshot = await fetchMemorySnapshot(session.id);
            if (!isError) {
                assistantMsg.tools = extractLatestTurnTools(snapshot);
            }
            renderMessages();
        };

        es.addEventListener('token', (event) => {
            assistantMsg.content += event.data;
            if (activeBody) {
                activeBody.innerHTML = renderMarkdown(assistantMsg.content) + '<span class="streaming-cursor"></span>';
                scrollToBottom();
            }
        });

        es.addEventListener('done', () => finish(false));

        es.addEventListener('error', (event) => {
            if (event && event.data) {
                finish(true, event.data);
            } else if (assistantMsg.content.length > 0) {
                finish(false);
            } else {
                finish(true);
            }
        });
    }

    function switchSession(id) {
        if (state.streaming) return;
        state.activeSessionId = id;
        renderSessions();
        renderMessages();
        fetchMemorySnapshot(id);
    }

    async function deleteSession(id) {
        if (state.streaming || state.sessions.length <= 1) return;
        await fetch(`/api/assistant/sessions/${encodeURIComponent(id)}/memory`, { method: 'DELETE' }).catch(() => {});
        state.sessions = state.sessions.filter(s => s.id !== id);
        if (state.activeSessionId === id) {
            state.activeSessionId = state.sessions[0].id;
        }
        renderSessions();
        renderMessages();
        fetchMemorySnapshot(state.activeSessionId);
    }

    function createSession() {
        if (state.streaming) return;
        const maxExisting = state.sessions.reduce((max, s) => {
            const match = /^desk-(\d+)$/.exec(s.id);
            return match ? Math.max(max, Number(match[1])) : max;
        }, 0);
        const nextNum = maxExisting + 1;
        const id = `desk-${nextNum}`;
        state.sessions.unshift({ id, name: `营业厅工位 #${nextNum}`, messages: [] });
        state.activeSessionId = id;
        renderSessions();
        renderMessages();
        fetchMemorySnapshot(id);
    }

    async function clearCurrentMemory() {
        if (state.streaming) return;
        const session = getActiveSession();
        await fetch(`/api/assistant/sessions/${encodeURIComponent(session.id)}/memory`, { method: 'DELETE' }).catch(() => {});
        session.messages = [];
        renderMessages();
        fetchMemorySnapshot(session.id);
    }

    function autoResizeTextarea() {
        els.messageInput.style.height = 'auto';
        els.messageInput.style.height = Math.min(els.messageInput.scrollHeight, 140) + 'px';
    }

    // Event bindings
    els.newSessionBtn.addEventListener('click', createSession);
    els.clearMemoryBtn.addEventListener('click', clearCurrentMemory);
    els.refreshInspectorBtn.addEventListener('click', () => fetchMemorySnapshot(state.activeSessionId));
    els.toggleInspectorBtn.addEventListener('click', () => {
        const collapsed = els.appShell.classList.toggle('inspector-collapsed');
        els.toggleInspectorBtn.classList.toggle('active', !collapsed);
    });

    els.chatForm.addEventListener('submit', (e) => {
        e.preventDefault();
        sendMessage(els.messageInput.value);
    });

    els.messageInput.addEventListener('input', autoResizeTextarea);
    els.messageInput.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            sendMessage(els.messageInput.value);
        }
    });

    document.addEventListener('click', (e) => {
        const trigger = e.target.closest('[data-prompt]');
        if (trigger && !state.streaming) {
            sendMessage(trigger.getAttribute('data-prompt'));
        }
    });

    // Init
    renderSessions();
    renderMessages();
    fetchMemorySnapshot(state.activeSessionId);
})();
