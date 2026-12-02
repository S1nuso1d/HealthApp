from app.services.barcode_utils import clean_barcode, country_hint, to_ean13


def make_ean13(body12: str) -> str:
    """Достраивает контрольную цифру EAN-13 (чтобы в тестах были настоящие валидные коды)."""
    total = sum(int(c) * (3 if i % 2 else 1) for i, c in enumerate(body12))
    return body12 + str((10 - total % 10) % 10)
from app.services.fatsecret_catalog import parse_fatsecret_food
from app.services.nutrition_label_parser import parse_label_text


def test_barcode_checksum_and_formats():
    ru = make_ean13("460700155103")
    assert clean_barcode(ru) == ru
    assert clean_barcode(ru[:-1] + str((int(ru[-1]) + 1) % 10)) is None
    assert clean_barcode("4006381333931") == "4006381333931"  # валидный EAN-13
    assert clean_barcode("4006381333932") is None  # опечатка в контрольной цифре
    assert clean_barcode("12345") is None
    assert clean_barcode(" 4006-3813 33931 ") == "4006381333931"
    assert clean_barcode(None) is None


def test_upc_and_gtin14_become_ean13():
    assert to_ean13("036000291452") == "0036000291452"
    assert to_ean13("04006381333931") == "4006381333931"
    assert to_ean13("96385074") == "96385074"


def test_country_hint_for_russia_and_neighbours():
    assert country_hint(make_ean13("460700155103")) == "RU"
    assert country_hint(make_ean13("460000000000")) == "RU" and country_hint(make_ean13("469999999999")) == "RU"
    assert country_hint(make_ean13("481000000000")) == "BY"
    assert country_hint(make_ean13("482000000000")) == "UA"
    assert country_hint(make_ean13("487000000000")) == "KZ"
    assert country_hint("4006381333931") is None  # Германия: подсказки нет
    assert country_hint("123") is None


def test_fatsecret_per_100g_conversion():
    payload = {"food": {"food_name": "Кефир", "brand_name": "Простоквашино", "servings": {"serving": [
        {"metric_serving_unit": "ml", "metric_serving_amount": "250.000", "calories": "100", "protein": "7.5", "fat": "2.5", "carbohydrate": "10"},
    ]}}}
    food = parse_fatsecret_food(payload, "4607001551034")
    assert food["calories_100g"] == 40.0 and food["protein_g_100g"] == 3.0
    assert food["fat_g_100g"] == 1.0 and food["carbs_g_100g"] == 4.0
    assert food["is_complete"] and food["source"] == "fatsecret"


def test_fatsecret_prefers_100g_serving_and_handles_single_dict():
    payload = {"food": {"food_name": "Хлеб", "servings": {"serving": {
        "metric_serving_unit": "g", "metric_serving_amount": "100.000", "calories": "250", "protein": "8", "fat": "3", "carbohydrate": "48"}}}}
    assert parse_fatsecret_food(payload)["calories_100g"] == 250.0
    assert parse_fatsecret_food({"error": {"code": 1}}) is None
    assert parse_fatsecret_food({"food": {"food_name": "X", "servings": {"serving": {"metric_serving_unit": "oz", "metric_serving_amount": "1"}}}}) is None


def test_label_russian_sentence():
    r = parse_label_text("Пищевая ценность в 100 г продукта: белки 12 г, жиры 8 г, углеводы 30 г. Энергетическая ценность 250 ккал (1046 кДж)")
    assert (r["protein_g_100g"], r["fat_g_100g"], r["carbs_g_100g"], r["calories_100g"]) == (12.0, 8.0, 30.0, 250.0)
    assert r["complete"] and r["consistent"] and r["basis"] == "per_100g"


def test_label_table_with_units_in_header_and_decimal_comma():
    r = parse_label_text("Белки, г 12,5\nЖиры, г 8,0\nв том числе насыщенные жиры, г 3,1\nУглеводы, г 30,0\nКалорийность, ккал 252")
    assert r["fat_g_100g"] == 8.0  # строка «насыщенные жиры» пропущена
    assert r["protein_g_100g"] == 12.5 and r["calories_100g"] == 252.0


def test_label_energy_only_in_kj_and_estimation():
    r = parse_label_text("на 100 г: белки 10 г жиры 5 г углеводы 20 г энергия 1000 кДж")
    assert r["calories_100g"] == 239.0 and any("кДж" in w for w in r["warnings"])
    est = parse_label_text("на 100 г белки 10 г жиры 5 г углеводы 20 г")
    assert est["energy_estimated"] and est["calories_100g"] == 165.0


def test_label_flags_inconsistent_numbers():
    r = parse_label_text("на 100 г белки 10 г жиры 5 г углеводы 20 г 900 ккал")
    assert r["consistent"] is False and any("не сходится" in w for w in r["warnings"])


def test_label_per_serving_is_scaled_to_100g():
    r = parse_label_text("В порции 30 г: белки 3 г жиры 1,5 г углеводы 18 г 100 ккал")
    assert r["basis"] == "per_serving_scaled" and r["protein_g_100g"] == 10.0 and r["calories_100g"] == 333.0


def test_label_tolerates_ocr_gluing_numbers_to_words():
    r = parse_label_text("Energy 250 kcal Protein 12g Fat8qg Carbohydrate 30 g per 100 g")
    assert r["fat_g_100g"] == 8.0 and r["protein_g_100g"] == 12.0 and r["complete"]
    ru = parse_label_text("на 100 г белки12г жиры8г углеводы30г 250 ккал")
    assert (ru["protein_g_100g"], ru["fat_g_100g"], ru["carbs_g_100g"]) == (12.0, 8.0, 30.0)


def test_label_english_and_missing_fields():
    r = parse_label_text("Nutrition per 100 g Energy 250 kcal Protein 12 g Fat 8 g Carbohydrate 30 g")
    assert r["complete"] and r["calories_100g"] == 250.0
    empty = parse_label_text("просто текст без цифр")
    assert empty["complete"] is False and empty["warnings"]
