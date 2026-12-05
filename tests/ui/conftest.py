"""Спільні фікстури системних UI-тестів (Selenium + Chrome).

Змінні середовища:
  BASE_URL                      адреса фронтенду (за замовчуванням http://localhost)
  ADMIN_USERNAME / ADMIN_PASSWORD
  MANAGER_USERNAME / MANAGER_PASSWORD     завідуюча, закріплена за гуртожитком із кімнатами
  RESIDENT_USERNAME / RESIDENT_PASSWORD   мешканець з активним договором
  HEADLESS=0                    показати вікно браузера
Тести ролі, для якої не задано облікові дані, пропускаються (skip).
"""
import os

import pytest
from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

BASE_URL = os.environ.get("BASE_URL", "http://localhost").rstrip("/")


def credentials(role):
    user = os.environ.get(f"{role}_USERNAME")
    password = os.environ.get(f"{role}_PASSWORD")
    if not user or not password:
        pytest.skip(f"Не задано {role}_USERNAME / {role}_PASSWORD")
    return user, password


@pytest.fixture
def driver():
    options = webdriver.ChromeOptions()
    if os.environ.get("HEADLESS", "1") != "0":
        options.add_argument("--headless=new")
    options.add_argument("--window-size=1366,900")
    drv = webdriver.Chrome(options=options)
    drv.implicitly_wait(0)
    yield drv
    drv.quit()


def wait(drv, timeout=10):
    return WebDriverWait(drv, timeout)


def open_login(drv):
    drv.get(f"{BASE_URL}/#/login")
    drv.execute_script("localStorage.clear(); sessionStorage.clear();")
    drv.get(f"{BASE_URL}/#/login")
    return wait(drv).until(EC.visibility_of_element_located((By.CSS_SELECTOR, "form#login")))


def login(drv, role):
    user, password = credentials(role)
    form = open_login(drv)
    form.find_element(By.NAME, "username").send_keys(user)
    form.find_element(By.NAME, "password").send_keys(password)
    form.find_element(By.CSS_SELECTOR, "button").click()
    wait(drv).until(lambda d: len(d.find_elements(By.CSS_SELECTOR, "#nav a")) > 0)


def menu(drv):
    return [a.text.strip() for a in drv.find_elements(By.CSS_SELECTOR, "#nav a")]
