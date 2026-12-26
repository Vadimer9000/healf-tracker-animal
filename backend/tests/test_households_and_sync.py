from __future__ import annotations

import pytest
from httpx import AsyncClient

from app.config import INVITE_CODE_ALPHABET
from app.premium import grant_premium_for_email
from tests.conftest import auth_headers, register_user


@pytest.mark.asyncio
async def test_household_invite_join_leave_and_owner_protection(client: AsyncClient, app_instance):
    owner = await register_user(client, "owner@example.com", display_name="Владелец")
    member = await register_user(client, "member@example.com", display_name="Участник")
    await grant_premium_for_email(app_instance.state.db, "owner@example.com", days=30, ai_quota=10)

    owner_h = auth_headers(owner["accessToken"])
    member_h = auth_headers(member["accessToken"])

    # Create 6-char invite code without ambiguous 0/O/1/I
    inv_resp = await client.post("/v1/households/invite", headers=owner_h)
    assert inv_resp.status_code == 201
    code = inv_resp.json()["code"]
    assert len(code) == 6
    assert all(ch in INVITE_CODE_ALPHABET for ch in code)
    assert set(code).isdisjoint({"0", "O", "1", "I"})

    # Free family member joins Premium household using valid invite
    join_resp = await client.post("/v1/households/join", json={"code": code.lower()}, headers=member_h)
    assert join_resp.status_code == 200
    assert len(join_resp.json()["members"]) == 2
    assert join_resp.json()["id"] == owner["user"]["householdId"]

    # Reuse fails
    reuse_resp = await client.post("/v1/households/join", json={"code": code}, headers=member_h)
    assert reuse_resp.status_code == 409
    assert reuse_resp.json()["code"] == "INVITE_ALREADY_USED"

    # Member inherits Premium from household owner
    member_me = await client.get("/v1/auth/me", headers=member_h)
    assert member_me.status_code == 200
    assert member_me.json()["isPremium"] is True
    assert member_me.json()["premiumStatus"]["inheritedFromHouseholdOwner"] is True
    assert member_me.json()["premiumStatus"]["quotaScope"] == "HOUSEHOLD"

    # Owner cannot leave while another member is inside
    owner_leave = await client.post("/v1/households/leave", headers=owner_h)
    assert owner_leave.status_code == 400
    assert owner_leave.json()["code"] == "OWNER_CANNOT_LEAVE"

    # Member leaves and gets a new personal household
    mem_leave = await client.post("/v1/households/leave", headers=member_h)
    assert mem_leave.status_code == 200
    assert mem_leave.json()["id"] != owner["user"]["householdId"]
    assert len(mem_leave.json()["members"]) == 1

    # Member loses inherited Premium after leaving
    sync_blocked = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=member_h)
    assert sync_blocked.status_code == 403
    assert sync_blocked.json()["code"] == "PREMIUM_REQUIRED"


@pytest.mark.asyncio
async def test_household_merge_on_join_and_split_by_pet_owner_on_leave(client: AsyncClient, app_instance):
    owner1 = await register_user(client, "own1@example.com", display_name="Хозяин 1")
    owner2 = await register_user(client, "own2@example.com", display_name="Хозяин 2")
    db = app_instance.state.db
    await grant_premium_for_email(db, "own1@example.com", days=30)
    await grant_premium_for_email(db, "own2@example.com", days=30)

    h1 = auth_headers(owner1["accessToken"])
    h2 = auth_headers(owner2["accessToken"])

    # Owner 1 has Pet 1; Owner 2 has Pet 2 and Pet 3
    p1 = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "pets",
                    "uuid": "pet-1",
                    "updatedAt": 1000,
                    "isDeleted": False,
                    "payload": {"uuid": "pet-1", "name": "Мурка", "species": "CAT"},
                },
                {
                    "entityType": "weightRecords",
                    "uuid": "w-pet1",
                    "updatedAt": 1001,
                    "isDeleted": False,
                    "payload": {"uuid": "w-pet1", "petUuid": "pet-1", "weightGrams": 4100.0},
                },
            ],
        },
        headers=h1,
    )
    assert p1.status_code == 200
    c1 = p1.json()["serverTime"]

    p2 = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "pets",
                    "uuid": "pet-2",
                    "updatedAt": 1000,
                    "isDeleted": False,
                    "payload": {"uuid": "pet-2", "name": "Рекс", "species": "DOG"},
                },
                {
                    "entityType": "pets",
                    "uuid": "pet-3",
                    "updatedAt": 1001,
                    "isDeleted": False,
                    "payload": {"uuid": "pet-3", "name": "Буся", "species": "RAT"},
                },
                {
                    "entityType": "weightRecords",
                    "uuid": "w-pet2",
                    "updatedAt": 1002,
                    "isDeleted": False,
                    "payload": {"uuid": "w-pet2", "petUuid": "pet-2", "weightGrams": 18000.0},
                },
            ],
        },
        headers=h2,
    )
    assert p2.status_code == 200

    # Owner 2 joins Owner 1's household -> all 3 pets merge cleanly
    inv = await client.post("/v1/households/invite", headers=h1)
    assert inv.status_code == 201
    join_resp = await client.post("/v1/households/join", json={"code": inv.json()["code"]}, headers=h2)
    assert join_resp.status_code == 200

    merged_pull = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=h1)
    merged_pets = {
        c["uuid"]: c["payload"].get("ownerUserId")
        for c in merged_pull.json()["changes"]
        if c["entityType"] == "pets" and not c["isDeleted"]
    }
    assert merged_pets == {
        "pet-1": owner1["user"]["id"],
        "pet-2": owner2["user"]["id"],
        "pet-3": owner2["user"]["id"],
    }
    before_leave_cursor = merged_pull.json()["serverTime"]

    # Owner 2 leaves -> Pet 2 & Pet 3 go to Owner 2, Pet 1 stays with Owner 1
    leave_resp = await client.post("/v1/households/leave", headers=h2)
    assert leave_resp.status_code == 200
    assert leave_resp.json()["id"] != owner1["user"]["householdId"]

    o2_after = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=h2)
    o2_live_pets = {c["uuid"] for c in o2_after.json()["changes"] if c["entityType"] == "pets" and not c["isDeleted"]}
    o2_live_weights = {c["uuid"] for c in o2_after.json()["changes"] if c["entityType"] == "weightRecords" and not c["isDeleted"]}
    assert o2_live_pets == {"pet-2", "pet-3"}
    assert o2_live_weights == {"w-pet2"}

    # Owner 1 sees tombstones on incremental sync & only Pet 1 remains alive
    o1_delta = await client.post("/v1/sync", json={"sinceServerTs": before_leave_cursor, "changes": []}, headers=h1)
    deleted_pets = {c["uuid"] for c in o1_delta.json()["changes"] if c["entityType"] == "pets" and c["isDeleted"]}
    assert deleted_pets == {"pet-2", "pet-3"}

    o1_full = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=h1)
    o1_live_pets = {c["uuid"] for c in o1_full.json()["changes"] if c["entityType"] == "pets" and not c["isDeleted"]}
    assert o1_live_pets == {"pet-1"}


@pytest.mark.asyncio
async def test_delta_sync_composite_cursor_pagination_same_timestamp(client: AsyncClient, app_instance):
    user = await register_user(client, "page@example.com", display_name="Pager")
    db = app_instance.state.db
    await grant_premium_for_email(db, "page@example.com", days=30)
    hh_id = user["user"]["householdId"]
    uid = user["user"]["id"]

    # Insert 5 records sharing the exact same server_modified_at (legacy batch shape)
    for i in range(5):
        await db.execute(
            """
            INSERT INTO sync_records (
                household_id, entity_type, uuid, updated_at, is_deleted,
                payload_json, server_modified_at, updated_by_user_id
            )
            VALUES (?, 'weightRecords', ?, ?, 0, '{}', 50000, ?)
            """,
            (hh_id, f"w-{i}", 1000 + i, uid),
        )
    await db.commit()

    headers = auth_headers(user["accessToken"])
    seen: list[str] = []
    since_ts = 0
    after_type = None
    after_uuid = None
    pages = 0
    while True:
        pages += 1
        resp = await client.post(
            "/v1/sync",
            json={
                "sinceServerTs": since_ts,
                "afterEntityType": after_type,
                "afterUuid": after_uuid,
                "limit": 2,
                "changes": [],
            },
            headers=headers,
        )
        assert resp.status_code == 200
        data = resp.json()
        seen.extend(c["uuid"] for c in data["changes"])
        if not data["hasMore"]:
            break
        since_ts = data["serverTime"]
        after_type = data["lastEntityType"]
        after_uuid = data["lastUuid"]
        assert pages <= 5

    assert set(seen) == {f"w-{i}" for i in range(5)}
    assert len(seen) == 5


@pytest.mark.asyncio
async def test_delta_sync_lww_conflicts_and_isolation(client: AsyncClient, app_instance):
    alice = await register_user(client, "sync_a@example.com", display_name="Алиса")
    bob = await register_user(client, "sync_b@example.com", display_name="Боб")
    stranger = await register_user(client, "stranger@example.com", display_name="Чужой")
    db = app_instance.state.db
    await grant_premium_for_email(db, "sync_a@example.com", days=30)
    await grant_premium_for_email(db, "stranger@example.com", days=30)

    alice_h = auth_headers(alice["accessToken"])
    bob_h = auth_headers(bob["accessToken"])
    stranger_h = auth_headers(stranger["accessToken"])

    # Bob joins Alice's household
    inv = await client.post("/v1/households/invite", headers=alice_h)
    await client.post("/v1/households/join", json={"code": inv.json()["code"]}, headers=bob_h)

    # Reject unknown entityType
    bad = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "unknownTable",
                    "uuid": "x1",
                    "updatedAt": 100,
                    "isDeleted": False,
                    "payload": {},
                }
            ],
        },
        headers=alice_h,
    )
    assert bad.status_code == 400
    assert bad.json()["code"] == "INVALID_ENTITY_TYPE"

    # Alice pushes pet-1 (updatedAt=2000)
    r1 = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "pets",
                    "uuid": "pet-1",
                    "updatedAt": 2000,
                    "isDeleted": False,
                    "payload": {"uuid": "pet-1", "name": "Буся", "species": "RAT", "updatedAt": 2000},
                }
            ],
        },
        headers=alice_h,
    )
    assert r1.status_code == 200
    assert r1.json()["acceptedUuids"] == ["pet-1"]
    assert r1.json()["changes"] == []  # accepted own write is NOT echoed back
    alice_cursor = r1.json()["serverTime"]

    # Bob pushes stale version (updatedAt=1500) -> server rejects overwrite & returns newer version
    r2 = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "pets",
                    "uuid": "pet-1",
                    "updatedAt": 1500,
                    "isDeleted": False,
                    "payload": {"uuid": "pet-1", "name": "Старое", "species": "RAT", "updatedAt": 1500},
                }
            ],
        },
        headers=bob_h,
    )
    assert r2.status_code == 200
    assert r2.json()["acceptedUuids"] == []
    assert len(r2.json()["changes"]) == 1
    assert r2.json()["changes"][0]["payload"]["name"] == "Буся"
    assert r2.json()["changes"][0]["updatedAt"] == 2000

    # Bob adds a weight record
    r3 = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": r2.json()["serverTime"],
            "changes": [
                {
                    "entityType": "weightRecords",
                    "uuid": "w-1",
                    "updatedAt": 3000,
                    "isDeleted": False,
                    "payload": {"uuid": "w-1", "petUuid": "pet-1", "weightGrams": 420.0},
                }
            ],
        },
        headers=bob_h,
    )
    assert r3.status_code == 200
    assert r3.json()["acceptedUuids"] == ["w-1"]

    # Alice pulls delta since alice_cursor -> gets ONLY Bob's weight record
    r4 = await client.post(
        "/v1/sync",
        json={"sinceServerTs": alice_cursor, "changes": []},
        headers=alice_h,
    )
    assert r4.status_code == 200
    assert len(r4.json()["changes"]) == 1
    assert r4.json()["changes"][0]["entityType"] == "weightRecords"
    assert r4.json()["changes"][0]["uuid"] == "w-1"

    # Stranger household sees ZERO records
    r_stranger = await client.post(
        "/v1/sync",
        json={"sinceServerTs": 0, "changes": []},
        headers=stranger_h,
    )
    assert r_stranger.status_code == 200
    assert r_stranger.json()["changes"] == []


@pytest.mark.asyncio
async def test_delta_sync_accepts_v6_food_and_portion_fields(client: AsyncClient, app_instance):
    user = await register_user(client, "v6sync@example.com", display_name="V6")
    await grant_premium_for_email(app_instance.state.db, "v6sync@example.com", days=30)
    headers = auth_headers(user["accessToken"])

    resp = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "foodProfiles",
                    "uuid": "food-temp-1",
                    "updatedAt": 3000,
                    "isDeleted": False,
                    "payload": {
                        "uuid": "food-temp-1",
                        "petUuid": "pet-1",
                        "brandName": "Gastrointestinal",
                        "dailyAmount": 180.0,
                        "isTemporary": True,
                        "overridesFoodUuid": "food-main-1",
                        "endDateEpochDay": 20800,
                        "episodeUuid": "ep-1",
                        "autoDeductEnabled": True,
                        "autoDeductBufferMinutes": 60,
                        "updatedAt": 3000,
                    },
                },
                {
                    "entityType": "taskActionLogs",
                    "uuid": "log-portion-1",
                    "updatedAt": 3001,
                    "isDeleted": False,
                    "payload": {
                        "uuid": "log-portion-1",
                        "petUuid": "pet-1",
                        "occurrenceKey": "food_day:food-temp-1:20795",
                        "sourceType": "FOOD_FEEDING",
                        "sourceUuid": "food-temp-1",
                        "scheduledAt": 3000,
                        "status": "COMPLETED",
                        "actedAt": 3001,
                        "actualAmountGrams": 70.0,
                        "portionFraction": 0.3333,
                        "isAutoLogged": True,
                        "updatedAt": 3001,
                    },
                },
            ],
        },
        headers=headers,
    )
    assert resp.status_code == 200, resp.text
    assert set(resp.json()["acceptedUuids"]) == {"food-temp-1", "log-portion-1"}


@pytest.mark.asyncio
async def test_delta_sync_accepts_ai_chat_and_change_logs(client: AsyncClient, app_instance):
    user = await register_user(client, "aisync@example.com", display_name="AISync")
    await grant_premium_for_email(app_instance.state.db, "aisync@example.com", days=30)
    headers = auth_headers(user["accessToken"])

    resp = await client.post(
        "/v1/sync",
        json={
            "sinceServerTs": 0,
            "changes": [
                {
                    "entityType": "aiChatThreads",
                    "uuid": "thread-1",
                    "updatedAt": 4000,
                    "isDeleted": False,
                    "payload": {"uuid": "thread-1", "title": "Вес Рекса", "isPinned": False, "updatedAt": 4000},
                },
                {
                    "entityType": "aiChatMessages",
                    "uuid": "msg-1",
                    "updatedAt": 4001,
                    "isDeleted": False,
                    "payload": {"uuid": "msg-1", "threadUuid": "thread-1", "role": "USER", "text": "Привет", "updatedAt": 4001},
                },
                {
                    "entityType": "aiChangeLogs",
                    "uuid": "chg-1",
                    "updatedAt": 4002,
                    "isDeleted": False,
                    "payload": {"uuid": "chg-1", "entityType": "weightRecords", "recordUuid": "w-1", "operation": "CREATE", "updatedAt": 4002},
                },
            ],
        },
        headers=headers,
    )
    assert resp.status_code == 200, resp.text
    assert set(resp.json()["acceptedUuids"]) == {"thread-1", "msg-1", "chg-1"}
