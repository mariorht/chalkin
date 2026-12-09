"""Android App Links verification file."""


def test_assetlinks_file_for_chalkin_app(client):
    response = client.get("/.well-known/assetlinks.json")
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("application/json")

    data = response.json()
    assert len(data) == 1
    statement = data[0]
    assert statement["relation"] == ["delegate_permission/common.handle_all_urls"]
    target = statement["target"]
    assert target["namespace"] == "android_app"
    assert target["package_name"] == "es.chalkin.app"
    assert target["sha256_cert_fingerprints"]
    assert len(target["sha256_cert_fingerprints"][0].split(":")) == 32
