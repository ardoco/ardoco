from typing import Optional, TYPE_CHECKING


def decorator(fn):
    return fn


@decorator
class DecoratedClass:
    pass


@decorator
def decorated_fn():
    pass


@decorator
async def async_decorated():
    await decorated_fn()


async def async_plain():
    return 1


def outer():
    def nested():
        return 2

    x = (lambda y: y + 1)(3)
    return nested()


def with_match(value):
    match value:
        case 1:
            def inside_match():
                return 1
        case _:
            pass


def with_walrus():
    if (n := 10) > 5:
        return n
    return 0


def with_hints(a: int, b: Optional[str] = None) -> str:
    return f"hello {a}"


def class_inside():
    class Local:
        def method(self):
            return 1

    return Local()


def unpack_mismatch():
    a, b = f()


def annotated_with_value():
    x: int = 5
    return x


class AnnotatedFields:
    id: int
    name: str


def f():
    return (1, 2, 3)


# Python 3.12-style type parameter on a class (B4: must not drop the class).
class GenericBox[T]:
    def get(self) -> T:
        pass


# B5: imports / defs inside module-level control flow
try:
    from collections import OrderedDict
except ImportError:
    OrderedDict = dict


if TYPE_CHECKING:
    from typing import Any


if True:
    def defined_inside_if():
        return 1

    class ClassInsideIf:
        pass

    skipped_var = 42