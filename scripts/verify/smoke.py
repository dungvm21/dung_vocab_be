#!/usr/bin/env python3
"""Behavior-freeze smoke scenario for the DDD refactor verification.

Usage: smoke.py <BASE_URL> <OUT_JSONL>
Emits one JSON object per step: {"step": ..., "status": ..., "body": ...}
Covers auth (register/login/refresh+reuse/logout), deck CRUD, card CRUD,
study (quiz/answer/progress/star), reviews (due/submit/save/enroll/saved/delete),
anonymous + wrong-owner calls.
"""
import json
import sys
import urllib.request
import urllib.error

BASE = sys.argv[1].rstrip('/')
OUT = sys.argv[2]
steps = []


def call(name, method, path, token=None, body=None):
    url = BASE + path if path else BASE
    req = urllib.request.Request(url, method=method)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(req, data=data) as resp:
            status, text = resp.status, resp.read().decode()
    except urllib.error.HTTPError as e:
        status, text = e.code, e.read().decode()
    except Exception as e:  # connection refused etc.
        status, text = 0, str(e)
    steps.append({'step': name, 'status': status, 'body': text})
    return text


def j(body, expr):
    try:
        return eval(expr, {}, {'d': json.loads(body)})
    except Exception:
        return None


# ---------- auth: user1 (owner) ----------
r = call('register', 'POST', '/api/auth/register',
         body={'username': 'owner_user', 'email': 'owner_user@test.io', 'password': 'Password1'})
acc1 = j(r, "d['accessToken']")
ref1 = j(r, "d['refreshToken']")

call('login_username', 'POST', '/api/auth/login', body={'usernameOrEmail': 'owner_user', 'password': 'Password1'})
call('login_email', 'POST', '/api/auth/login', body={'usernameOrEmail': 'owner_user@test.io', 'password': 'Password1'})
call('login_wrong_password', 'POST', '/api/auth/login', body={'usernameOrEmail': 'owner_user', 'password': 'nope'})
call('login_missing_field', 'POST', '/api/auth/login', body={'password': 'Password1'})

# refresh rotation: burn ref1 → ref2; reuse of ref1 must revoke the whole family
r = call('refresh_rotate', 'POST', '/api/auth/refresh', body={'refreshToken': ref1})
ref2 = j(r, "d['refreshToken']")
call('refresh_reuse_burnt', 'POST', '/api/auth/refresh', body={'refreshToken': ref1})
call('refresh_after_family_revoked', 'POST', '/api/auth/refresh', body={'refreshToken': ref2})
call('refresh_garbage', 'POST', '/api/auth/refresh', body={'refreshToken': 'garbage-token'})

# fresh tokens for the rest of the scenario
r = call('relogin', 'POST', '/api/auth/login', body={'usernameOrEmail': 'owner_user', 'password': 'Password1'})
acc1 = j(r, "d['accessToken']")
ref_live = j(r, "d['refreshToken']")

call('logout', 'POST', '/api/auth/logout', body={'refreshToken': ref_live})
call('logout_idempotent_again', 'POST', '/api/auth/logout', body={'refreshToken': ref_live})

# ---------- auth: user2 (attacker / other learner) ----------
r = call('register_user2', 'POST', '/api/auth/register',
         body={'username': 'intruder_user', 'email': 'intruder_user@test.io', 'password': 'Password2'})
acc2 = j(r, "d['accessToken']")

# ---------- anonymous calls ----------
call('anon_get_me', 'GET', '/api/decks/me')
call('anon_get_deck_missing', 'GET', '/api/decks/424242')
call('anon_post_deck', 'POST', '/api/decks', body={'title': 'x', 'description': '', 'category': '', 'isPublic': True})
call('anon_review_save', 'POST', '/api/reviews/1/save')
call('anon_review_submit', 'POST', '/api/reviews/1', body={'quality': 3})

# ---------- deck CRUD (user1) ----------
r = call('deck_create_public', 'POST', '/api/decks', token=acc1,
         body={'title': 'Smoke Deck', 'description': 'd', 'category': 'test', 'isPublic': True})
deck_id = j(r, "d['id']")
call('deck_create_private', 'POST', '/api/decks', token=acc1,
     body={'title': 'Secret Deck', 'description': 's', 'category': 'test', 'isPublic': False})
call('deck_search_public', 'GET', '/api/decks/search?q=Smoke')
call('deck_get_public_anon', 'GET', f'/api/decks/{deck_id}')
call('deck_get_missing', 'GET', '/api/decks/424243')
call('deck_get_private_deck2_anon', 'GET', f'/api/decks/{deck_id + 1}')
r = call('deck_me_user1', 'GET', '/api/decks/me?page=0&size=50', token=acc1)
call('deck_me_user2', 'GET', '/api/decks/me?page=0&size=50', token=acc2)
call('deck_update_owner', 'PUT', f'/api/decks/{deck_id}', token=acc1,
     body={'title': 'Smoke Deck v2', 'description': 'd2', 'category': 'test', 'isPublic': True})
call('deck_update_wrong_owner', 'PUT', f'/api/decks/{deck_id}', token=acc2,
     body={'title': 'hacked', 'description': '', 'category': '', 'isPublic': True})
call('deck_get_wrong_owner', 'GET', f'/api/decks/{deck_id + 1}', token=acc2)  # private deck of user1
call('deck_delete_wrong_owner', 'DELETE', f'/api/decks/{deck_id}', token=acc2)

# ---------- card CRUD ----------
for term, definition, hint in [('alpha', 'first', 'h1'), ('beta', 'second', 'h2'),
                               ('gamma', 'third', 'h3'), ('delta', 'fourth', 'h4')]:
    call(f'card_create_{term}', 'POST', f'/api/decks/{deck_id}/cards', token=acc1,
         body={'term': term, 'definition': definition, 'hint': hint})
r = call('card_list_anon', 'GET', f'/api/decks/{deck_id}/cards')
card_ids = sorted(c['id'] for c in json.loads(r)) if r else []
card1 = card_ids[0] if card_ids else 0
call('card_list_user2', 'GET', f'/api/decks/{deck_id}/cards', token=acc2)
call('card_update_owner', 'PUT', f'/api/decks/{deck_id}/cards/{card1}', token=acc1,
     body={'term': 'alpha2', 'definition': 'first2', 'hint': 'h1'})
call('card_update_wrong_owner', 'PUT', f'/api/decks/{deck_id}/cards/{card1}', token=acc2,
     body={'term': 'hacked', 'definition': 'x', 'hint': ''})
call('card_create_on_missing_deck', 'POST', '/api/decks/424244/cards', token=acc1,
     body={'term': 'x', 'definition': 'y', 'hint': ''})

# ---------- study ----------
call('study_quiz_anon', 'GET', f'/api/decks/{deck_id}/study/quiz')
call('study_quiz_auth', 'GET', f'/api/decks/{deck_id}/study/quiz?count=10', token=acc1)
call('study_quiz_user2', 'GET', f'/api/decks/{deck_id}/study/quiz?count=10', token=acc2)
call('study_answer_correct', 'POST', f'/api/decks/{deck_id}/study/answer', token=acc1,
     body={'cardId': card1, 'selectedCardId': card1, 'mode': 'MULTIPLE_CHOICE'})
call('study_answer_wrong', 'POST', f'/api/decks/{deck_id}/study/answer', token=acc1,
     body={'cardId': card1, 'selectedCardId': 999999, 'mode': 'MULTIPLE_CHOICE'})
call('study_answer_missing_card', 'POST', f'/api/decks/{deck_id}/study/answer', token=acc1,
     body={'cardId': 424245, 'selectedCardId': 424245})
call('study_progress_auth', 'GET', f'/api/decks/{deck_id}/study/progress', token=acc1)
call('study_progress_anon', 'GET', f'/api/decks/{deck_id}/study/progress')
call('star_toggle_on', 'POST', f'/api/decks/{deck_id}/study/cards/{card1}/star', token=acc1)
call('star_toggle_off', 'POST', f'/api/decks/{deck_id}/study/cards/{card1}/star', token=acc1)
call('star_missing_card', 'POST', f'/api/decks/{deck_id}/study/cards/424246/star', token=acc1)

# ---------- reviews ----------
call('review_save', 'POST', f'/api/reviews/{card1}/save', token=acc1)
call('review_save_again', 'POST', f'/api/reviews/{card1}/save', token=acc1)
call('review_save_missing_card', 'POST', '/api/reviews/424247/save', token=acc1)
r = call('review_due', 'GET', '/api/reviews/due?limit=5', token=acc1)
call('review_submit_good', 'POST', f'/api/reviews/{card1}', token=acc1, body={'quality': 3})
call('review_submit_easy', 'POST', f'/api/reviews/{card1}', token=acc1, body={'quality': 4})
call('review_submit_again', 'POST', f'/api/reviews/{card1}', token=acc1, body={'quality': 1})
call('review_submit_invalid_quality', 'POST', f'/api/reviews/{card1}', token=acc1, body={'quality': 5})
call('review_saved_ids', 'GET', '/api/reviews/saved', token=acc1)
call('review_enroll_deck', 'POST', f'/api/reviews/decks/{deck_id}/enroll', token=acc1)
call('review_enroll_again', 'POST', f'/api/reviews/decks/{deck_id}/enroll', token=acc1)
call('review_submit_missing_card', 'POST', '/api/reviews/424248', token=acc1, body={'quality': 3})
call('review_delete', 'DELETE', f'/api/reviews/{card1}', token=acc1)
call('review_delete_again', 'DELETE', f'/api/reviews/{card1}', token=acc1)
call('review_due_after_delete', 'GET', '/api/reviews/due?limit=5', token=acc1)

# ---------- deck delete (notification path: user2 studied nothing, but check event flow) ----------
call('deck_delete_by_user2', 'DELETE', f'/api/decks/{deck_id}', token=acc2)
call('deck_delete_owner', 'DELETE', f'/api/decks/{deck_id}', token=acc1)
call('deck_get_after_delete', 'GET', f'/api/decks/{deck_id}')
call('deck_me_after_delete', 'GET', '/api/decks/me?page=0&size=50', token=acc1)

with open(OUT, 'w') as f:
    for s in steps:
        f.write(json.dumps(s) + '\n')
print(f'smoke complete: {len(steps)} steps -> {OUT}', file=sys.stderr)
