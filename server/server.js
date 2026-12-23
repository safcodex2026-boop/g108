'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { WebSocketServer } = require('ws');

const PORT = Number(process.env.PORT || 10808);
const PUBLIC_DIR = path.join(__dirname, 'public');
const APK_FILENAME = 'card108.apk';
const APK_PATH = path.join(PUBLIC_DIR, APK_FILENAME);
const MAX_PLAYERS = 4;
const MIN_PLAYERS = 2;
const INITIAL_HAND_SIZE = 5;
const TARGET_SCORE = 108;
const HALVED_SCORE = 54;
const QUEEN_BONUS = 30;

const SUITS = ['SPADES', 'CLUBS', 'DIAMONDS', 'HEARTS'];
const SUIT_LABELS_RU = {
  SPADES: 'Пики',
  CLUBS: 'Трефы',
  DIAMONDS: 'Бубны',
  HEARTS: 'Черви',
};
const SUIT_SYMBOLS = {
  SPADES: '♠',
  CLUBS: '♣',
  DIAMONDS: '♦',
  HEARTS: '♥',
};
const RANKS_36 = ['SIX', 'SEVEN', 'EIGHT', 'NINE', 'TEN', 'JACK', 'QUEEN', 'KING', 'ACE'];
const RANKS_54 = ['TWO', 'THREE', 'FOUR', 'FIVE', ...RANKS_36];
const RANK_POINTS = {
  TWO: 2, THREE: 3, FOUR: 4, FIVE: 5, SIX: 6, SEVEN: 7, EIGHT: 8, NINE: 9, TEN: 10,
  JACK: 2, QUEEN: 30, KING: 4, ACE: 11, JOKER: 15,
};
const RANK_LABELS = {
  TWO: '2', THREE: '3', FOUR: '4', FIVE: '5', SIX: '6', SEVEN: '7', EIGHT: '8', NINE: '9', TEN: '10',
  JACK: 'В', QUEEN: 'Д', KING: 'К', ACE: 'Т', JOKER: 'Дж',
};
const BOT_NAMES = ['Алексей', 'Марина', 'Дмитрий', 'София', 'Максим', 'Елена'];

const rooms = new Map(); // roomCode -> Room
const matchQueue = []; // [{ ws, name, avatarIndex }]

function uid(prefix = 'id') {
  return `${prefix}_${crypto.randomBytes(4).toString('hex')}`;
}

function generateRoomCode() {
  for (let i = 0; i < 50; i++) {
    const code = String(Math.floor(100000 + Math.random() * 899999));
    if (!rooms.has(code)) return code;
  }
  return String(Date.now()).slice(-6);
}

function shuffle(arr) {
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

function createDeck(deckSize) {
  const ranks = deckSize === 'DECK_54' ? RANKS_54 : RANKS_36;
  const deck = [];
  for (const suit of SUITS) {
    for (const rank of ranks) {
      deck.push({ id: `${suit}_${rank}`, suit, rank });
    }
  }
  if (deckSize === 'DECK_54') {
    deck.push({ id: 'JOKER_RED', suit: 'HEARTS', rank: 'JOKER' });
    deck.push({ id: 'JOKER_BLACK', suit: 'SPADES', rank: 'JOKER' });
  }
  return shuffle(deck);
}

function displayName(card) {
  return card.rank === 'JOKER' ? 'Джокер' : `${RANK_LABELS[card.rank]}${SUIT_SYMBOLS[card.suit]}`;
}

function isSinglePlayable(card, topCard, orderedSuit, penaltyType, penaltySuit) {
  if (!topCard) return true;
  if (penaltyType === 'DRAW_KING_SPADES') return false;
  if (penaltyType === 'DRAW_SEVEN') return card.rank === 'SEVEN';
  if (penaltyType === 'DRAW_SIX') {
    if (card.rank === 'SIX') return true;
    const reqSuit = penaltySuit || topCard.suit;
    return card.rank === 'SEVEN' && card.suit === reqSuit;
  }
  if (penaltyType === 'SKIP_ACE') return card.rank === 'ACE';
  if (card.rank === 'QUEEN' || card.rank === 'JOKER') return true;
  const activeSuit = orderedSuit || topCard.suit;
  if (card.suit === activeSuit) return true;
  if (topCard.rank === 'JOKER') return true;
  return card.rank === topCard.rank;
}

function isForbiddenAfterDraw(card) {
  return card.rank === 'ACE' || card.rank === 'QUEEN' || card.rank === 'SIX' || card.rank === 'SEVEN';
}

function isDrawnPlayableImmediately(card, topCard, orderedSuit, penaltyType) {
  if (isForbiddenAfterDraw(card)) return false;
  if (penaltyType !== 'NONE') return false;
  if (!topCard) return true;
  if (card.rank === 'JOKER' || topCard.rank === 'JOKER') return true;
  const activeSuit = orderedSuit || topCard.suit;
  return card.suit === activeSuit;
}

function pickBestSuit(hand) {
  if (!hand.length) return 'SPADES';
  let best = 'SPADES';
  let bestScore = -1;
  for (const s of SUITS) {
    const score = hand.filter((c) => c.suit === s && c.rank !== 'QUEEN').length * 10 +
      hand.filter((c) => c.suit === s).length;
    if (score > bestScore) {
      bestScore = score;
      best = s;
    }
  }
  return best;
}

function applyScoreRule(prev, delta) {
  const before = prev + delta;
  if (before === TARGET_SCORE) return { before, final: HALVED_SCORE, halved: true, eliminated: false };
  if (before === -TARGET_SCORE) return { before, final: -HALVED_SCORE, halved: true, eliminated: false };
  if (before > TARGET_SCORE) return { before, final: before, halved: false, eliminated: true };
  return { before, final: before, halved: false, eliminated: false };
}

class Room {
  constructor(code) {
    this.roomCode = code;
    this.phase = 'LOBBY';
    this.settings = {
      deckSize: 'DECK_36',
      kingOfSpadesEnabled: true,
      turnTimeoutSeconds: 30,
    };
    this.players = [];
    this.deck = [];
    this.discardPile = [];
    this.orderedSuit = null;
    this.roundNumber = 0;
    this.firstPlayerId = '';
    this.currentTurnPlayerId = '';
    this.penaltyType = 'NONE';
    this.penaltyDrawCount = 0;
    this.penaltySuit = null;
    this.drawnCardThisTurnId = null;
    this.awaitingSuitChoice = false;
    this.turnSecondsLeft = 30;
    this.drawForFirstHistory = [];
    this.drawForFirstWinnerId = null;
    this.roundSummary = null;
    this.matchWinnerId = null;
    this.lastMove = null;
    this.moveSeq = 0;
    this.timerInterval = null;
    this.botTimeout = null;
    this.ceremonyTimeout = null;
    this.lastActivityMs = Date.now();
  }

  touch() {
    this.lastActivityMs = Date.now();
  }

  sendTo(player, payload) {
    if (player.ws && player.ws.readyState === 1) {
      player.ws.send(JSON.stringify(payload));
    }
  }

  broadcastReaction(reaction) {
    const payload = JSON.stringify({ type: 'REACTION', reaction });
    for (const p of this.players) {
      if (!p.isBot && p.ws && p.ws.readyState === 1) p.ws.send(payload);
    }
  }

  activePlayers() {
    return this.players.filter((p) => !p.isEliminated);
  }

  nextActivePlayer(fromId) {
    const act = this.activePlayers();
    if (!act.length) return null;
    const idx = act.findIndex((p) => p.id === fromId);
    return act[(idx + 1) % act.length];
  }

  sortHand(hand) {
    hand.sort((a, b) => {
      const sd = SUITS.indexOf(a.suit) - SUITS.indexOf(b.suit);
      if (sd !== 0) return sd;
      return RANKS_54.indexOf(a.rank) - RANKS_54.indexOf(b.rank);
    });
  }

  addHuman(ws, name, avatarIndex, reconnectToken, isHost = false) {
    this.touch();
    if (reconnectToken) {
      const existing = this.players.find((p) => !p.isBot && p.reconnectToken === reconnectToken);
      if (existing) {
        existing.ws = ws;
        existing.isConnected = true;
        if (name) existing.name = String(name).slice(0, 18);
        this.sendTo(existing, {
          type: 'JOINED',
          playerId: existing.id,
          reconnectToken: existing.reconnectToken,
          roomCode: this.roomCode,
          state: this.buildStateFor(existing.id),
        });
        this.broadcastStates();
        return existing;
      }
    }
    if (this.phase !== 'LOBBY') {
      ws.send(JSON.stringify({ type: 'ERROR', message: 'Партия уже началась' }));
      return null;
    }
    if (this.players.length >= MAX_PLAYERS) {
      ws.send(JSON.stringify({ type: 'ERROR', message: 'Комната заполнена' }));
      return null;
    }
    const p = {
      id: uid('p'),
      name: String(name || `Игрок ${this.players.length + 1}`).slice(0, 18),
      avatarIndex: Number(avatarIndex || 0) % 6,
      isBot: false,
      isHost,
      isConnected: true,
      isEliminated: false,
      score: 0,
      seatOrder: this.players.length,
      reconnectToken: uid('rt'),
      hand: [],
      ws,
    };
    this.players.push(p);
    this.sendTo(p, {
      type: 'JOINED',
      playerId: p.id,
      reconnectToken: p.reconnectToken,
      roomCode: this.roomCode,
      state: this.buildStateFor(p.id),
    });
    this.broadcastStates();
    return p;
  }

  disconnect(playerId) {
    const p = this.players.find((x) => x.id === playerId);
    if (!p) return;
    p.isConnected = false;
    p.ws = null;
    if (this.phase === 'LOBBY' && !p.isHost) {
      this.players = this.players.filter((x) => x.id !== playerId);
      this.players.forEach((pl, i) => { pl.seatOrder = i; });
    }
    this.broadcastStates();
    if (this.phase === 'PLAYING' && this.currentTurnPlayerId === playerId) {
      this.scheduleAutoAction(2500);
    }
  }

  addBot(requesterId) {
    const req = this.players.find((p) => p.id === requesterId);
    if (!req || !req.isHost || this.phase !== 'LOBBY' || this.players.length >= MAX_PLAYERS) return;
    const used = new Set(this.players.map((p) => p.name));
    const name = BOT_NAMES.find((n) => !used.has(n)) || `Бот ${this.players.length + 1}`;
    this.players.push({
      id: uid('bot'),
      name,
      avatarIndex: (this.players.length + 1) % 6,
      isBot: true,
      isHost: false,
      isConnected: true,
      isEliminated: false,
      score: 0,
      seatOrder: this.players.length,
      reconnectToken: '',
      hand: [],
      ws: null,
    });
    this.broadcastStates();
  }

  removeBot(requesterId, botId) {
    const req = this.players.find((p) => p.id === requesterId);
    if (!req || !req.isHost || this.phase !== 'LOBBY') return;
    this.players = this.players.filter((p) => !(p.id === botId && p.isBot));
    this.players.forEach((pl, i) => { pl.seatOrder = i; });
    this.broadcastStates();
  }

  updateSettings(requesterId, msg) {
    const req = this.players.find((p) => p.id === requesterId);
    if (!req || !req.isHost || this.phase !== 'LOBBY') return;
    if (msg.deckSize === 'DECK_36' || msg.deckSize === 'DECK_54') this.settings.deckSize = msg.deckSize;
    if (typeof msg.kingOfSpadesEnabled === 'boolean') this.settings.kingOfSpadesEnabled = msg.kingOfSpadesEnabled;
    if (typeof msg.turnTimeoutSeconds === 'number') {
      this.settings.turnTimeoutSeconds = Math.max(15, Math.min(60, msg.turnTimeoutSeconds));
    }
    this.broadcastStates();
  }

  startMatch(requesterId, force = false) {
    if (!force) {
      const req = this.players.find((p) => p.id === requesterId);
      if (!req || !req.isHost) return;
    }
    if (this.players.length < MIN_PLAYERS) {
      const req = this.players.find((p) => p.id === requesterId);
      if (req) this.sendTo(req, { type: 'ERROR', message: 'Нужно минимум 2 игрока' });
      return;
    }
    this.stopTimers();
    this.roundNumber = 0;
    this.firstPlayerId = '';
    this.currentTurnPlayerId = '';
    this.matchWinnerId = null;
    this.roundSummary = null;
    this.discardPile = [];
    this.deck = [];
    this.orderedSuit = null;
    this.penaltyType = 'NONE';
    this.penaltyDrawCount = 0;
    this.penaltySuit = null;
    this.drawnCardThisTurnId = null;
    this.awaitingSuitChoice = false;
    this.drawForFirstHistory = [];
    this.drawForFirstWinnerId = null;
    for (const p of this.players) {
      p.score = 0;
      p.isEliminated = false;
      p.hand = [];
    }
    this.phase = 'DRAW_FOR_FIRST';
    this.broadcastStates();
    this.runDrawForFirst();
  }

  runDrawForFirst() {
    const ceremonyDeck = createDeck(this.settings.deckSize);
    let idx = 0;
    let seq = 0;

    const step = () => {
      if (this.phase !== 'DRAW_FOR_FIRST' || !this.players.length) return;
      if (!ceremonyDeck.length) ceremonyDeck.push(...createDeck(this.settings.deckSize));
      const card = ceremonyDeck.pop();
      const player = this.players[idx % this.players.length];
      const isWinner = card.rank === 'ACE';
      this.drawForFirstHistory.push({
        seq: ++seq,
        playerId: player.id,
        playerName: player.name,
        card,
        isWinnerAce: isWinner,
      });
      if (isWinner) {
        this.drawForFirstWinnerId = player.id;
        this.firstPlayerId = player.id;
        this.broadcastStates();
        this.ceremonyTimeout = setTimeout(() => this.beginRound(), 1500);
        return;
      }
      this.broadcastStates();
      idx++;
      this.ceremonyTimeout = setTimeout(step, 620);
    };
    this.ceremonyTimeout = setTimeout(step, 400);
  }

  beginRound() {
    this.stopTimers();
    this.roundNumber++;
    this.roundSummary = null;
    this.discardPile = [];
    this.orderedSuit = null;
    this.penaltyType = 'NONE';
    this.penaltyDrawCount = 0;
    this.penaltySuit = null;
    this.drawnCardThisTurnId = null;
    this.awaitingSuitChoice = false;

    this.deck = createDeck(this.settings.deckSize);
    const active = this.activePlayers();
    for (const p of this.players) p.hand = [];
    for (let i = 0; i < INITIAL_HAND_SIZE; i++) {
      for (const p of active) {
        const c = this.drawOne();
        if (c) p.hand.push(c);
      }
    }
    for (const p of active) this.sortHand(p.hand);
    if (!active.some((p) => p.id === this.firstPlayerId)) this.firstPlayerId = active[0].id;
    this.currentTurnPlayerId = this.firstPlayerId;
    this.phase = 'PLAYING';
    this.turnSecondsLeft = this.settings.turnTimeoutSeconds;
    const starter = active.find((p) => p.id === this.firstPlayerId);
    this.recordMove(starter, 'ROUND_START', `Раунд ${this.roundNumber}! Первый ход: ${starter.name}`);
    this.broadcastStates();
    this.startTurnTimer();
    this.maybeScheduleBot();
  }

  drawOne() {
    if (!this.deck.length) {
      if (this.discardPile.length <= 1) return null;
      const top = this.discardPile.pop();
      this.deck = shuffle(this.discardPile);
      this.discardPile = [top];
      this.lastMove = {
        seq: ++this.moveSeq,
        playerId: '',
        playerName: 'Стол',
        action: 'SHUFFLE',
        cards: [],
        count: 0,
        suit: null,
        message: 'Колода перетасована',
      };
    }
    return this.deck.pop();
  }

  playCards(playerId, cardIds, chosenSuit = null) {
    this.touch();
    if (this.phase !== 'PLAYING' || this.currentTurnPlayerId !== playerId || this.awaitingSuitChoice) return;
    const p = this.players.find((x) => x.id === playerId);
    if (!p || !Array.isArray(cardIds) || !cardIds.length) return;

    const selected = [];
    const seen = new Set();
    for (const id of cardIds) {
      if (seen.has(id)) return;
      seen.add(id);
      const found = p.hand.find((c) => c.id === id);
      if (!found) return;
      selected.push(found);
    }

    if (selected.some((c) => c.rank === 'QUEEN') && selected.length > 1) {
      return this.sendTo(p, { type: 'ERROR', message: 'Даму можно сбрасывать только по одной' });
    }
    const baseRank = selected[0].rank;
    if (selected.some((c) => c.rank !== baseRank)) {
      return this.sendTo(p, { type: 'ERROR', message: 'Можно сбрасывать только одинаковый номинал' });
    }
    const topCard = this.discardPile.length ? this.discardPile[this.discardPile.length - 1] : null;
    if (this.drawnCardThisTurnId) {
      const drawn = p.hand.find((c) => c.id === this.drawnCardThisTurnId);
      if (!drawn || !isDrawnPlayableImmediately(drawn, topCard, this.orderedSuit, this.penaltyType)) {
        return this.sendTo(p, { type: 'ERROR', message: 'Туз, Даму, 6 и 7 нельзя сбрасывать сразу после добора' });
      }
      if (!selected.some((c) => c.id === this.drawnCardThisTurnId)) {
        return this.sendTo(p, { type: 'ERROR', message: 'Включите взятую карту в сброс' });
      }
    } else if (!isSinglePlayable(selected[0], topCard, this.orderedSuit, this.penaltyType, this.penaltySuit)) {
      return this.sendTo(p, { type: 'ERROR', message: 'Недопустимый ход' });
    }

    this.applyPlay(p, selected, chosenSuit);
  }

  applyPlay(player, played, chosenSuit) {
    const ids = new Set(played.map((c) => c.id));
    player.hand = player.hand.filter((c) => !ids.has(c.id));
    this.discardPile.push(...played);
    this.drawnCardThisTurnId = null;

    const last = played[played.length - 1];
    const count = played.length;
    this.orderedSuit = null;

    if (last.rank === 'QUEEN') {
      this.penaltyType = 'NONE';
      this.penaltyDrawCount = 0;
      this.penaltySuit = null;
    } else if (last.rank === 'SEVEN') {
      const base = (this.penaltyType === 'DRAW_SEVEN' || this.penaltyType === 'DRAW_SIX') ? this.penaltyDrawCount : 0;
      this.penaltyType = 'DRAW_SEVEN';
      this.penaltyDrawCount = base + count * 3;
      this.penaltySuit = last.suit;
    } else if (last.rank === 'SIX') {
      const base = this.penaltyType === 'DRAW_SIX' ? this.penaltyDrawCount : 0;
      this.penaltyType = 'DRAW_SIX';
      this.penaltyDrawCount = base + count;
      this.penaltySuit = last.suit;
    } else if (last.rank === 'ACE') {
      this.penaltyType = 'SKIP_ACE';
      this.penaltyDrawCount = count;
      this.penaltySuit = null;
    } else if (this.settings.kingOfSpadesEnabled && played.some((c) => c.rank === 'KING' && c.suit === 'SPADES')) {
      this.penaltyType = 'DRAW_KING_SPADES';
      this.penaltyDrawCount = 4;
      this.penaltySuit = 'SPADES';
    } else {
      this.penaltyType = 'NONE';
      this.penaltyDrawCount = 0;
      this.penaltySuit = null;
    }

    this.recordMove(
      player,
      'PLAY',
      count > 1 ? `${player.name} сбросил(а) ${played.map(displayName).join(' ')}` : `${player.name} кладёт ${displayName(last)}`,
      played,
      count,
    );

    if (!player.hand.length) {
      this.finishRound(player, played);
      return;
    }

    if (last.rank === 'QUEEN') {
      if (chosenSuit && SUITS.includes(chosenSuit)) {
        this.orderedSuit = chosenSuit;
        this.awaitingSuitChoice = false;
        this.recordMove(player, 'SUIT_ORDER', `${player.name} заказал(а) ${SUIT_LABELS_RU[chosenSuit]}`, [], 0, chosenSuit);
        this.advanceTurn();
      } else {
        this.awaitingSuitChoice = true;
        this.turnSecondsLeft = this.settings.turnTimeoutSeconds;
        this.broadcastStates();
        this.startTurnTimer();
        if (player.isBot || !player.isConnected) this.scheduleAutoAction(600);
      }
      return;
    }

    this.advanceTurn();
  }

  chooseSuit(playerId, suit) {
    if (this.phase !== 'PLAYING' || this.currentTurnPlayerId !== playerId || !this.awaitingSuitChoice) return;
    if (!SUITS.includes(suit)) return;
    const p = this.players.find((x) => x.id === playerId);
    if (!p) return;
    this.orderedSuit = suit;
    this.awaitingSuitChoice = false;
    this.recordMove(p, 'SUIT_ORDER', `${p.name} заказал(а) ${SUIT_LABELS_RU[suit]}`, [], 0, suit);
    this.advanceTurn();
  }

  drawOrPenalty(playerId) {
    this.touch();
    if (this.phase !== 'PLAYING' || this.currentTurnPlayerId !== playerId || this.awaitingSuitChoice) return;
    const p = this.players.find((x) => x.id === playerId);
    if (!p) return;

    if (this.penaltyType === 'DRAW_SIX' || this.penaltyType === 'DRAW_SEVEN' || this.penaltyType === 'DRAW_KING_SPADES') {
      const n = Math.max(1, this.penaltyDrawCount);
      for (let i = 0; i < n; i++) {
        const c = this.drawOne();
        if (c) p.hand.push(c);
      }
      this.sortHand(p.hand);
      this.penaltyType = 'NONE';
      this.penaltyDrawCount = 0;
      this.penaltySuit = null;
      this.recordMove(p, 'PENALTY_DRAW', `${p.name} берёт штраф: +${n}`, [], n);
      this.advanceTurn();
      return;
    }
    if (this.penaltyType === 'SKIP_ACE') {
      this.penaltyType = 'NONE';
      this.penaltyDrawCount = 0;
      this.penaltySuit = null;
      this.recordMove(p, 'SKIPPED', `${p.name} пропускает ход`);
      this.advanceTurn();
      return;
    }
    if (this.drawnCardThisTurnId) return;
    const card = this.drawOne();
    if (!card) {
      this.recordMove(p, 'PASS', 'Колода пуста — пас');
      this.advanceTurn();
      return;
    }
    p.hand.push(card);
    this.sortHand(p.hand);
    this.drawnCardThisTurnId = card.id;
    const topCard = this.discardPile.length ? this.discardPile[this.discardPile.length - 1] : null;
    const playable = isDrawnPlayableImmediately(card, topCard, this.orderedSuit, this.penaltyType);
    this.recordMove(p, 'DRAW', `${p.name} взял(а) карту`, [], 1);
    if (!playable) {
      this.broadcastStates();
      if (p.isBot) this.advanceTurn();
      else {
        this.turnSecondsLeft = Math.min(this.turnSecondsLeft, 6);
        this.startTurnTimer();
      }
    } else {
      this.broadcastStates();
    }
  }

  passTurn(playerId) {
    if (this.phase !== 'PLAYING' || this.currentTurnPlayerId !== playerId || this.awaitingSuitChoice) return;
    const p = this.players.find((x) => x.id === playerId);
    if (!p) return;
    if (this.penaltyType === 'SKIP_ACE') {
      this.penaltyType = 'NONE';
      this.penaltyDrawCount = 0;
      this.recordMove(p, 'SKIPPED', `${p.name} пропускает ход`);
      this.advanceTurn();
      return;
    }
    if (!this.drawnCardThisTurnId) return;
    this.recordMove(p, 'PASS', `${p.name} пасует`);
    this.advanceTurn();
  }

  finishRound(winner, lastPlayed) {
    this.stopTimers();
    this.awaitingSuitChoice = false;
    this.drawnCardThisTurnId = null;

    let penalizedId = null;
    let penalizedCount = 0;
    if (['DRAW_SIX', 'DRAW_SEVEN', 'DRAW_KING_SPADES'].includes(this.penaltyType)) {
      const next = this.nextActivePlayer(winner.id);
      if (next && next.id !== winner.id) {
        for (let i = 0; i < this.penaltyDrawCount; i++) {
          const c = this.drawOne();
          if (c) next.hand.push(c);
        }
        penalizedId = next.id;
        penalizedCount = this.penaltyDrawCount;
      }
    }

    const queenCount = lastPlayed.filter((c) => c.rank === 'QUEEN').length;
    const rows = [];
    for (const p of this.players) {
      if (p.isEliminated) {
        rows.push({
          playerId: p.id, playerName: p.name, avatarIndex: p.avatarIndex, isBot: p.isBot,
          cardsLeft: 0, penaltyCardsDrawnAtEnd: 0, roundDelta: 0, queenFinishBonusCount: 0,
          previousScore: p.score, newScoreBeforeRule: p.score, newScore: p.score,
          halvedBy108: false, eliminatedNow: false, isEliminated: true, isRoundWinner: false,
        });
        continue;
      }
      const isWinner = p.id === winner.id;
      const delta = isWinner
        ? -(queenCount * QUEEN_BONUS)
        : p.hand.reduce((sum, c) => sum + (RANK_POINTS[c.rank] || 0), 0);
      const upd = applyScoreRule(p.score, delta);
      const prev = p.score;
      p.score = upd.final;
      if (upd.eliminated) p.isEliminated = true;
      rows.push({
        playerId: p.id, playerName: p.name, avatarIndex: p.avatarIndex, isBot: p.isBot,
        cardsLeft: p.hand.length, penaltyCardsDrawnAtEnd: p.id === penalizedId ? penalizedCount : 0,
        roundDelta: delta, queenFinishBonusCount: isWinner ? queenCount : 0,
        previousScore: prev, newScoreBeforeRule: upd.before, newScore: upd.final,
        halvedBy108: upd.halved, eliminatedNow: upd.eliminated, isEliminated: p.isEliminated,
        isRoundWinner: isWinner,
      });
    }

    const active = this.activePlayers();
    this.firstPlayerId = !winner.isEliminated ? winner.id : (active[0] ? active[0].id : winner.id);
    this.roundSummary = {
      roundNumber: this.roundNumber,
      winnerId: winner.id,
      winnerName: winner.name,
      nextFirstPlayerId: this.firstPlayerId,
      rows,
    };
    this.penaltyType = 'NONE';
    this.penaltyDrawCount = 0;
    this.penaltySuit = null;

    if (active.length <= 1) {
      this.matchWinnerId = active[0] ? active[0].id : winner.id;
      this.phase = 'MATCH_OVER';
    } else {
      this.phase = 'ROUND_OVER';
    }
    this.broadcastStates();
  }

  advanceTurn() {
    this.drawnCardThisTurnId = null;
    this.awaitingSuitChoice = false;
    const next = this.nextActivePlayer(this.currentTurnPlayerId);
    if (!next) return;
    this.currentTurnPlayerId = next.id;
    this.turnSecondsLeft = this.settings.turnTimeoutSeconds;
    this.broadcastStates();
    this.startTurnTimer();
    this.maybeScheduleBot();
  }

  startTurnTimer() {
    if (this.timerInterval) clearInterval(this.timerInterval);
    if (this.phase !== 'PLAYING') return;
    this.timerInterval = setInterval(() => {
      if (this.phase !== 'PLAYING') return this.stopTimers();
      this.turnSecondsLeft = Math.max(0, this.turnSecondsLeft - 1);
      this.broadcastStates();
      if (this.turnSecondsLeft === 0) {
        this.performAutoAction();
      }
    }, 1000);
  }

  maybeScheduleBot() {
    if (this.botTimeout) clearTimeout(this.botTimeout);
    const p = this.players.find((x) => x.id === this.currentTurnPlayerId);
    if (!p) return;
    if (p.isBot) this.scheduleAutoAction(850);
    else if (!p.isConnected) this.scheduleAutoAction(2500);
  }

  scheduleAutoAction(ms) {
    if (this.botTimeout) clearTimeout(this.botTimeout);
    this.botTimeout = setTimeout(() => this.performAutoAction(), ms);
  }

  performAutoAction() {
    if (this.phase !== 'PLAYING') return;
    const p = this.players.find((x) => x.id === this.currentTurnPlayerId);
    if (!p) return;

    if (this.awaitingSuitChoice) {
      this.chooseSuit(p.id, pickBestSuit(p.hand));
      return;
    }

    const topCard = this.discardPile.length ? this.discardPile[this.discardPile.length - 1] : null;
    if (this.drawnCardThisTurnId) {
      const drawn = p.hand.find((c) => c.id === this.drawnCardThisTurnId);
      if (drawn && isDrawnPlayableImmediately(drawn, topCard, this.orderedSuit, this.penaltyType)) {
        const sameRank = p.hand.filter((c) => c.rank === drawn.rank && c.rank !== 'QUEEN' && c.id !== drawn.id);
        const preferredSuit = pickBestSuit(p.hand.filter((c) => c.rank !== drawn.rank));
        const combo = [drawn, ...sameRank].sort((a, b) => (a.suit === preferredSuit ? 1 : 0) - (b.suit === preferredSuit ? 1 : 0));
        this.applyPlay(p, combo, null);
      } else {
        this.passTurn(p.id);
      }
      return;
    }

    const playable = p.hand.filter((c) => isSinglePlayable(c, topCard, this.orderedSuit, this.penaltyType, this.penaltySuit));
    if (!playable.length) {
      this.drawOrPenalty(p.id);
      return;
    }
    const queens = playable.filter((c) => c.rank === 'QUEEN');
    if (p.hand.length === 1 && queens.length) {
      this.applyPlay(p, [queens[0]], null);
      return;
    }
    const nonQueens = playable.filter((c) => c.rank !== 'QUEEN');
    if (nonQueens.length) {
      const starter = nonQueens[0];
      const multi = [starter, ...p.hand.filter((c) => c.rank === starter.rank && c.id !== starter.id && c.rank !== 'QUEEN')];
      this.applyPlay(p, multi, null);
      return;
    }
    const q = queens[0];
    this.applyPlay(p, [q], pickBestSuit(p.hand.filter((c) => c.id !== q.id)));
  }

  recordMove(player, action, message, cards = [], count = 0, suit = null) {
    this.lastMove = {
      seq: ++this.moveSeq,
      playerId: player ? player.id : '',
      playerName: player ? player.name : 'Стол',
      action,
      cards,
      count,
      suit,
      message,
    };
  }

  buildStateFor(forPlayerId) {
    const me = this.players.find((p) => p.id === forPlayerId);
    const isMyTurn = this.phase === 'PLAYING' && this.currentTurnPlayerId === forPlayerId;
    const topCard = this.discardPile.length ? this.discardPile[this.discardPile.length - 1] : null;
    let playableCardIds = [];
    let drawnCardPlayable = false;

    if (me && isMyTurn && !this.awaitingSuitChoice) {
      if (this.drawnCardThisTurnId) {
        const d = me.hand.find((c) => c.id === this.drawnCardThisTurnId);
        if (d && isDrawnPlayableImmediately(d, topCard, this.orderedSuit, this.penaltyType)) {
          playableCardIds = me.hand
            .filter((c) => c.rank === d.rank && c.rank !== 'QUEEN')
            .map((c) => c.id);
          drawnCardPlayable = true;
        }
      } else {
        playableCardIds = me.hand
          .filter((c) => isSinglePlayable(c, topCard, this.orderedSuit, this.penaltyType, this.penaltySuit))
          .map((c) => c.id);
      }
    }

    return {
      roomCode: this.roomCode,
      phase: this.phase,
      settings: this.settings,
      players: this.players.map((p) => ({
        id: p.id,
        name: p.name,
        avatarIndex: p.avatarIndex,
        isBot: p.isBot,
        isHost: p.isHost,
        isConnected: p.isConnected,
        isEliminated: p.isEliminated,
        score: p.score,
        cardCount: p.hand.length,
        seatOrder: p.seatOrder,
      })),
      myPlayerId: forPlayerId,
      myHand: me ? me.hand : [],
      playableCardIds,
      discardTop: this.discardPile.slice(-3),
      orderedSuit: this.orderedSuit,
      deckCount: this.deck.length,
      roundNumber: this.roundNumber,
      currentTurnPlayerId: this.currentTurnPlayerId,
      firstPlayerId: this.firstPlayerId,
      penaltyType: this.penaltyType,
      penaltyDrawCount: this.penaltyDrawCount,
      penaltySuit: this.penaltySuit,
      drawnCardThisTurnId: this.drawnCardThisTurnId,
      drawnCardPlayable,
      awaitingSuitChoice: isMyTurn && this.awaitingSuitChoice,
      turnSecondsLeft: this.turnSecondsLeft,
      turnTotalSeconds: this.settings.turnTimeoutSeconds,
      drawForFirstHistory: this.drawForFirstHistory,
      drawForFirstWinnerId: this.drawForFirstWinnerId,
      roundSummary: this.roundSummary,
      matchWinnerId: this.matchWinnerId,
      lastMove: this.lastMove,
      hostIp: '',
    };
  }

  broadcastStates() {
    for (const p of this.players) {
      if (!p.isBot && p.isConnected) {
        this.sendTo(p, {
          type: 'STATE',
          playerId: p.id,
          roomCode: this.roomCode,
          state: this.buildStateFor(p.id),
        });
      }
    }
  }

  stopTimers() {
    if (this.timerInterval) clearInterval(this.timerInterval);
    if (this.botTimeout) clearTimeout(this.botTimeout);
    if (this.ceremonyTimeout) clearTimeout(this.ceremonyTimeout);
    this.timerInterval = null;
    this.botTimeout = null;
    this.ceremonyTimeout = null;
  }
}

function tryFormMatch() {
  while (matchQueue.length >= 2) {
    const batch = matchQueue.splice(0, Math.min(4, matchQueue.length));
    const room = new Room(generateRoomCode());
    rooms.set(room.roomCode, room);
    batch.forEach((entry, idx) => {
      if (entry.ws.readyState === 1) {
        const p = room.addHuman(entry.ws, entry.name, entry.avatarIndex, null, idx === 0);
        if (p) {
          entry.ws._roomCode = room.roomCode;
          entry.ws._playerId = p.id;
        }
      }
    });
    if (room.players.length >= 2) {
      room.startMatch(null, true);
    }
  }
}

// Cleanup idle rooms every 5 min
setInterval(() => {
  const cutoff = Date.now() - 30 * 60 * 1000;
  for (const [code, room] of rooms.entries()) {
    const anyOnline = room.players.some((p) => !p.isBot && p.isConnected);
    if (!anyOnline && room.lastActivityMs < cutoff) {
      room.stopTimers();
      rooms.delete(code);
    }
  }
}, 5 * 60 * 1000);

function getApkInfo() {
  try {
    const stat = fs.statSync(APK_PATH);
    if (stat.isFile() && stat.size > 0) {
      return { ready: true, sizeBytes: stat.size, mtime: stat.mtime };
    }
  } catch {
    // APK file not uploaded yet
  }
  return { ready: false, sizeBytes: 0, mtime: null };
}

function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} Б`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} КБ`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} МБ`;
}

function renderDownloadPage(apkInfo) {
  const updatedText = apkInfo.mtime
    ? apkInfo.mtime.toLocaleString('ru-RU', { timeZone: 'UTC', hour12: false }) + ' UTC'
    : '—';
  const downloadBlock = apkInfo.ready
    ? `
      <a class="btn-download" href="/download/${APK_FILENAME}">
        Скачать APK (${formatBytes(apkInfo.sizeBytes)})
      </a>
      <p class="meta">Файл: ${APK_FILENAME} · Обновлён: ${updatedText}</p>
      <div class="steps">
        <h2>Как установить</h2>
        <ol>
          <li>Нажмите кнопку «Скачать APK» выше.</li>
          <li>Откройте скачанный файл <code>${APK_FILENAME}</code>.</li>
          <li>Если Android попросит, разрешите установку из этого источника.</li>
          <li>Запустите «108 Карты» — онлайн-сервер уже встроен.</li>
        </ol>
      </div>
    `
    : `
      <div class="missing">
        <strong>Файл игры ещё не загружен на сервер.</strong>
        <p>Скопируйте собранный APK в <code>/opt/card108/public/${APK_FILENAME}</code> — ссылка появится автоматически без перезапуска контейнера.</p>
      </div>
    `;

  return `<!doctype html>
<html lang="ru">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>108 Карты — Скачать для Android</title>
  <style>
    :root {
      color-scheme: dark;
      --bg: #05261a;
      --card: #0b3c2a;
      --gold: #d9b45a;
      --gold-bright: #f2d27a;
      --text: #f5f0e1;
      --muted: #b7c4bc;
      --ok: #5ee39a;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 20px;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: radial-gradient(circle at top, #0f563b 0%, var(--bg) 68%);
      color: var(--text);
    }
    .card {
      width: 100%;
      max-width: 480px;
      background: rgba(11, 60, 42, 0.94);
      border: 1px solid rgba(217, 180, 90, 0.45);
      border-radius: 22px;
      padding: 28px 24px;
      box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
      text-align: center;
    }
    .badge {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 6px 12px;
      border-radius: 999px;
      background: rgba(94, 227, 154, 0.12);
      border: 1px solid rgba(94, 227, 154, 0.35);
      color: var(--ok);
      font-size: 13px;
      margin-bottom: 14px;
    }
    .dot {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      background: var(--ok);
    }
    h1 {
      margin: 0 0 8px;
      font-size: 34px;
      letter-spacing: 0.5px;
      color: var(--gold-bright);
    }
    .subtitle {
      margin: 0 0 22px;
      color: var(--muted);
      line-height: 1.5;
      font-size: 15px;
    }
    .stats {
      display: flex;
      gap: 10px;
      margin-bottom: 22px;
    }
    .stat {
      flex: 1;
      padding: 12px 10px;
      border-radius: 14px;
      background: rgba(5, 38, 26, 0.72);
      border: 1px solid rgba(217, 180, 90, 0.22);
    }
    .stat-val {
      font-size: 20px;
      font-weight: 700;
      color: var(--gold-bright);
    }
    .stat-label {
      font-size: 12px;
      color: var(--muted);
      margin-top: 2px;
    }
    .btn-download {
      display: inline-block;
      width: 100%;
      padding: 15px 18px;
      border-radius: 14px;
      background: linear-gradient(135deg, var(--gold-bright), var(--gold));
      color: #05261a;
      text-decoration: none;
      font-size: 17px;
      font-weight: 700;
      box-shadow: 0 8px 24px rgba(217, 180, 90, 0.28);
    }
    .btn-download:hover { filter: brightness(1.05); }
    .meta {
      margin: 12px 0 0;
      font-size: 12px;
      color: var(--muted);
    }
    .steps, .missing {
      margin-top: 20px;
      padding: 14px 16px;
      border-radius: 14px;
      background: rgba(5, 38, 26, 0.72);
      border: 1px solid rgba(217, 180, 90, 0.2);
      text-align: left;
      font-size: 14px;
      line-height: 1.5;
      color: var(--muted);
    }
    .steps h2 {
      margin: 0 0 8px;
      font-size: 14px;
      color: var(--gold-bright);
    }
    .steps ol {
      margin: 0;
      padding-left: 20px;
    }
    .missing strong { color: var(--gold-bright); display: block; margin-bottom: 6px; }
    code {
      background: rgba(255, 255, 255, 0.08);
      padding: 1px 6px;
      border-radius: 6px;
      color: var(--text);
      font-size: 12px;
    }
  </style>
</head>
<body>
  <main class="card">
    <div class="badge"><span class="dot"></span>Сервер онлайн</div>
    <h1>108 Карты</h1>
    <p class="subtitle">Карточная игра для Android: одиночный режим, локальная сеть (Wi-Fi) и онлайн-мультиплеер.</p>
    <div class="stats">
      <div class="stat">
        <div class="stat-val">${rooms.size}</div>
        <div class="stat-label">Активных комнат</div>
      </div>
      <div class="stat">
        <div class="stat-val">${matchQueue.length}</div>
        <div class="stat-label">В поиске матча</div>
      </div>
    </div>
    ${downloadBlock}
  </main>
</body>
</html>`;
}

const server = http.createServer((req, res) => {
  const method = req.method || 'GET';
  if (method !== 'GET' && method !== 'HEAD') {
    res.writeHead(405, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Method Not Allowed');
    return;
  }

  let pathname = '/';
  try {
    pathname = new URL(req.url || '/', 'http://localhost').pathname;
  } catch {
    res.writeHead(400, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Bad Request');
    return;
  }

  if (pathname === '/health') {
    const apkInfo = getApkInfo();
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    if (method === 'HEAD') {
      res.end();
      return;
    }
    res.end(
      JSON.stringify({
        ok: true,
        rooms: rooms.size,
        queue: matchQueue.length,
        apkReady: apkInfo.ready,
        apkSizeBytes: apkInfo.sizeBytes,
      }),
    );
    return;
  }

  if (pathname === `/download/${APK_FILENAME}` || pathname === `/${APK_FILENAME}`) {
    const apkInfo = getApkInfo();
    if (!apkInfo.ready) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end(`Файл ${APK_FILENAME} ещё не загружен в /opt/card108/public/`);
      return;
    }
    res.writeHead(200, {
      'Content-Type': 'application/vnd.android.package-archive',
      'Content-Disposition': `attachment; filename="${APK_FILENAME}"`,
      'Content-Length': apkInfo.sizeBytes,
      'Cache-Control': 'no-cache',
      'X-Content-Type-Options': 'nosniff',
    });
    if (method === 'HEAD') {
      res.end();
      return;
    }
    const stream = fs.createReadStream(APK_PATH);
    stream.on('error', () => {
      if (!res.headersSent) {
        res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
      }
      res.end('Ошибка чтения APK');
    });
    stream.pipe(res);
    return;
  }

  if (pathname === '/' || pathname === '/index.html') {
    const html = renderDownloadPage(getApkInfo());
    res.writeHead(200, {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-cache',
    });
    if (method === 'HEAD') {
      res.end();
      return;
    }
    res.end(html);
    return;
  }

  res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
  res.end('Not Found');
});

const wss = new WebSocketServer({ server, path: '/ws' });

wss.on('connection', (ws) => {
  ws._roomCode = null;
  ws._playerId = null;

  ws.on('message', (raw) => {
    let msg;
    try {
      msg = JSON.parse(String(raw));
    } catch {
      return;
    }

    switch (msg.type) {
      case 'CREATE_ROOM': {
        const code = generateRoomCode();
        const room = new Room(code);
        rooms.set(code, room);
        const p = room.addHuman(ws, msg.name, msg.avatarIndex, null, true);
        if (p) {
          ws._roomCode = code;
          ws._playerId = p.id;
        }
        break;
      }
      case 'JOIN_ROOM': {
        const code = String(msg.roomCode || '').trim();
        const room = rooms.get(code);
        if (!room) {
          ws.send(JSON.stringify({ type: 'ERROR', message: 'Комната с таким кодом не найдена' }));
          return;
        }
        const p = room.addHuman(ws, msg.name, msg.avatarIndex, msg.reconnectToken, false);
        if (p) {
          ws._roomCode = code;
          ws._playerId = p.id;
        }
        break;
      }
      case 'MATCHMAKE': {
        if (!matchQueue.some((e) => e.ws === ws)) {
          matchQueue.push({ ws, name: msg.name || 'Игрок', avatarIndex: msg.avatarIndex || 0 });
        }
        ws.send(JSON.stringify({ type: 'MATCHMAKING', queuePosition: matchQueue.length }));
        tryFormMatch();
        break;
      }
      case 'CANCEL_MATCHMAKE': {
        const idx = matchQueue.findIndex((e) => e.ws === ws);
        if (idx >= 0) matchQueue.splice(idx, 1);
        break;
      }
      case 'ADD_BOT': {
        rooms.get(ws._roomCode)?.addBot(ws._playerId);
        break;
      }
      case 'REMOVE_BOT': {
        rooms.get(ws._roomCode)?.removeBot(ws._playerId, msg.targetPlayerId);
        break;
      }
      case 'UPDATE_SETTINGS': {
        rooms.get(ws._roomCode)?.updateSettings(ws._playerId, msg);
        break;
      }
      case 'START_MATCH': {
        rooms.get(ws._roomCode)?.startMatch(ws._playerId);
        break;
      }
      case 'RESTART_MATCH': {
        rooms.get(ws._roomCode)?.startMatch(ws._playerId);
        break;
      }
      case 'NEXT_ROUND': {
        const room = rooms.get(ws._roomCode);
        if (room && room.phase === 'ROUND_OVER') room.beginRound();
        break;
      }
      case 'PLAY_CARDS': {
        rooms.get(ws._roomCode)?.playCards(ws._playerId, msg.cardIds, msg.chosenSuit);
        break;
      }
      case 'CHOOSE_SUIT': {
        rooms.get(ws._roomCode)?.chooseSuit(ws._playerId, msg.chosenSuit);
        break;
      }
      case 'DRAW': {
        rooms.get(ws._roomCode)?.drawOrPenalty(ws._playerId);
        break;
      }
      case 'PASS': {
        rooms.get(ws._roomCode)?.passTurn(ws._playerId);
        break;
      }
      case 'REACTION': {
        const room = rooms.get(ws._roomCode);
        const p = room?.players.find((x) => x.id === ws._playerId);
        if (room && p && msg.emoji) {
          room.broadcastReaction({
            id: uid('rx'),
            playerId: p.id,
            playerName: p.name,
            emoji: String(msg.emoji).slice(0, 8),
            timestampMs: Date.now(),
          });
        }
        break;
      }
    }
  });

  ws.on('close', () => {
    const qIdx = matchQueue.findIndex((e) => e.ws === ws);
    if (qIdx >= 0) matchQueue.splice(qIdx, 1);
    if (ws._roomCode && ws._playerId) {
      rooms.get(ws._roomCode)?.disconnect(ws._playerId);
    }
  });
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`Card 108 WebSocket Server listening on ws://0.0.0.0:${PORT}/ws`);
});
