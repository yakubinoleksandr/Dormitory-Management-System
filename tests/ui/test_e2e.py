"""Системні (end-to-end) тести інтерфейсу Dormitory Management System — ЛР6.

Запуск (система піднята через docker compose up):
  pip install -r tests/ui/requirements.txt
  set ADMIN_USERNAME=admin & set ADMIN_PASSWORD=...   (Windows) або export ... (Linux/macOS)
  pytest tests/ui -v
"""
import time

from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC

from conftest import BASE_URL, login, menu, open_login, wait


def test_ui_001_wrong_password_shows_error(driver):
    """FR-19: невірний пароль — повідомлення на формі, вхід не виконано."""
    form = open_login(driver)
    form.find_element(By.NAME, "username").send_keys("admin")
    form.find_element(By.NAME, "password").send_keys("definitely-wrong")
    form.find_element(By.CSS_SELECTOR, "button").click()
    error = wait(driver).until(lambda d: d.find_element(By.ID, "error").text.strip() or False)
    assert "Невірний логін або пароль" in error
    assert driver.find_elements(By.CSS_SELECTOR, "#nav a") == []


def test_ui_002_empty_form_is_not_submitted(driver):
    """FR-19: порожні поля не відправляються (HTML required)."""
    form = open_login(driver)
    form.find_element(By.CSS_SELECTOR, "button").click()
    assert driver.execute_script("return document.querySelector('form#login').checkValidity()") is False


def test_ui_003_admin_menu(driver):
    """FR-19, NFR-04: адміністратор бачить лише свої розділи."""
    login(driver, "ADMIN")
    items = menu(driver)
    assert "Конфігурація" in items and "Глобальний пошук" in items
    assert "Мій кабінет" not in items and "Звіти" not in items
    assert "#/admin" in driver.current_url


def test_ui_004_manager_menu(driver):
    login(driver, "MANAGER")
    items = menu(driver)
    for expected in ["Номерний фонд", "Заяви на поселення", "Заявки на ремонт", "Оплати", "Звіти"]:
        assert expected in items
    assert "Конфігурація" not in items


def test_ui_005_resident_menu_and_map(driver):
    """FR-04 (D-05): мешканець бачить «Номерний фонд» свого гуртожитку з позначкою власної кімнати."""
    login(driver, "RESIDENT")
    items = menu(driver)
    assert "Мій кабінет" in items and "Номерний фонд" in items
    assert "Конфігурація" not in items and "Глобальний пошук" not in items
    driver.get(f"{BASE_URL}/#/rooms")
    wait(driver).until(lambda d: d.find_elements(By.CSS_SELECTOR, "#grid [data-room]"))
    assert "(ваша)" in driver.find_element(By.ID, "grid").text


def test_ui_006_forbidden_route_redirects_home(driver):
    """NFR-04: прямий перехід на чужий розділ повертає на домашню сторінку ролі."""
    login(driver, "RESIDENT")
    driver.get(f"{BASE_URL}/#/admin")
    driver.refresh()
    wait(driver).until(lambda d: "#/cabinet" in d.current_url)


def test_ui_007_logout(driver):
    """FR-19: після виходу показується форма входу, меню зникає."""
    login(driver, "ADMIN")
    driver.find_element(By.ID, "logout").click()
    wait(driver).until(EC.visibility_of_element_located((By.CSS_SELECTOR, "form#login")))
    assert not driver.find_element(By.ID, "sidebar").is_displayed()


def test_ui_008_dormitory_form_requires_address(driver):
    """FR-01 (D-08): форма нового гуртожитку не відправляється без адреси."""
    login(driver, "ADMIN")
    form = wait(driver).until(EC.visibility_of_element_located((By.CSS_SELECTOR, "form#dorm")))
    form.find_element(By.NAME, "nameOrNumber").send_keys("UI-test")
    form.find_element(By.NAME, "totalFloors").send_keys("3")
    assert driver.execute_script("return document.querySelector('form#dorm').checkValidity()") is False
    assert driver.execute_script("return document.querySelector('form#dorm [name=address]').validity.valueMissing") is True


def test_ui_009_rooms_map_loads_under_2s(driver):
    """NFR-01: карта номерного фонду відкривається за ≤ 2 с."""
    login(driver, "MANAGER")
    start = time.perf_counter()
    driver.get(f"{BASE_URL}/#/rooms")
    driver.refresh()
    wait(driver, 5).until(lambda d: d.find_elements(By.CSS_SELECTOR, "#grid [data-room]"))
    elapsed = time.perf_counter() - start
    print(f"Карта відкрилась за {elapsed:.2f} с, кімнат: {len(driver.find_elements(By.CSS_SELECTOR, '#grid [data-room]'))}")
    assert elapsed <= 2.0


def test_ui_010_layout_at_360px(driver):
    """NFR-08: на ширині 360 px немає горизонтальної прокрутки."""
    driver.set_window_size(360, 800)
    open_login(driver)
    width = driver.execute_script("return document.documentElement.scrollWidth")
    viewport = driver.execute_script("return window.innerWidth")
    assert width <= viewport, f"scrollWidth {width} > {viewport}"
