"""
Safe variable serializer for execution trace state.
Enforces:
- Depth limit (default: 3)
- Container length limit (default: 50 items)
- String length cap (default: 100 chars)
- Cycle / reference loop detection
- Safe repr() fallback for arbitrary objects
"""

import math

def safe_serialize(value, max_depth=3, max_len=50, max_str_len=100, seen=None):
    if seen is None:
        seen = set()

    # None, boolean, int, float
    if value is None:
        return None
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)):
        if math.isnan(value) or math.isinf(value):
            return str(value)
        return value
    
    # Strings
    if isinstance(value, str):
        if len(value) > max_str_len:
            return value[:max_str_len] + f"... [+{len(value) - max_str_len} chars]"
        return value

    # Bytes
    if isinstance(value, (bytes, bytearray)):
        b_repr = repr(value)
        if len(b_repr) > max_str_len:
            return b_repr[:max_str_len] + "..."
        return b_repr

    # Check depth limit
    if max_depth <= 0:
        return "<depth_limit_exceeded>"

    # Object reference loop detection
    val_id = id(value)
    if val_id in seen:
        return "<circular_ref>"

    # Sequences: list, tuple, set, frozenset
    if isinstance(value, (list, tuple, set, frozenset)):
        seen_child = seen.copy()
        seen_child.add(val_id)
        
        items = list(value)
        truncated = len(items) > max_len
        slice_items = items[:max_len]
        
        serialized = [
            safe_serialize(x, max_depth - 1, max_len, max_str_len, seen_child)
            for x in slice_items
        ]
        if truncated:
            serialized.append(f"... +{len(items) - max_len} more")
        return serialized

    # Mappings: dict
    if isinstance(value, dict):
        seen_child = seen.copy()
        seen_child.add(val_id)
        
        items = list(value.items())
        truncated = len(items) > max_len
        slice_items = items[:max_len]
        
        serialized_dict = {}
        for k, v in slice_items:
            # Keys converted to safe strings
            key_str = str(k) if isinstance(k, (int, float, bool, str)) else repr(k)
            if len(key_str) > 30:
                key_str = key_str[:30] + "..."
            serialized_dict[key_str] = safe_serialize(v, max_depth - 1, max_len, max_str_len, seen_child)
            
        if truncated:
            serialized_dict["__truncated__"] = f"... +{len(items) - max_len} more entries"
        return serialized_dict

    # Functions, modules, types
    if callable(value):
        return f"<function {getattr(value, '__name__', repr(value))}>"

    # Default fallback to safe repr
    try:
        r = repr(value)
        if len(r) > max_str_len:
            return r[:max_str_len] + "..."
        return r
    except Exception:
        return "<unprintable_object>"

