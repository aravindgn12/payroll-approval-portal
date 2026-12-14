"""Exercise a disposable local Compose demo with a synthetic payroll batch."""
import json
import os
from urllib.request import Request, urlopen
from uuid import uuid4


def api(path, token=None, payload=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    body = json.dumps(payload).encode() if payload is not None else None
    request = Request("http://127.0.0.1:3000/api/" + path, data=body, headers=headers)
    with urlopen(request, timeout=15) as response:
        return json.load(response)


def sign_in(user):
    return api("auth/login", payload={
        "username": user, "password": os.environ[user.upper() + "_PASSWORD"]
    })["token"]


if __name__ == "__main__":
    operator = sign_in("operator")
    account = next(a for a in api("accounts", operator) if a["number"] == "DEMO-INR")
    reference = "TEST-" + uuid4().hex[:12]
    batch = api("us3/batch", operator, {
        "batchReference": reference, "debitAccount": {"id": account["id"]}, "currency": "INR",
        "payments": [{"employeeId": "E1", "employeeName": "Example", "salaryAmount": 125,
                      "employeeAccountNo": "DEMO-1", "currency": "INR"}],
    })
    assert batch["createdBy"] == "operator" and batch["status"] == "PENDING"
    approver = sign_in("approver")
    assert any(b["batchReference"] == reference for b in api("us5/approval/pending", approver))
    api("us5/approval/approve", approver, {
        "batchReferences": [reference], "password": os.environ["APPROVER_PASSWORD"]
    })
    processed = api("us5/approval/processed", approver)
    assert any(b["batchReference"] == reference and b["status"] == "APPROVED" for b in processed)
    assert api("accounts/" + str(account["id"]), operator)["balance"] == account["balance"] - 125
    print("Local sign-in, submission, approval and simulated debit passed.")
